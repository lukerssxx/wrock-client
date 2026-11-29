package wrock.core.combat;

import org.junit.jupiter.api.Test;
import wrock.core.rotation.CameraSmoother;
import wrock.core.rotation.RotationManager;
import wrock.core.rotation.RotationMath;
import wrock.util.Easing;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Spec 5: feed synthetic positions through the real aim pipeline (AimController target ->
 * RotationManager in CLIENT mode -> camera) and assert monotonic convergence with no overshoot
 * at speeds below 1 degree per tick.
 */
class AimControllerTest {
    private static final double GCD = RotationMath.gcd(0.5);
    private static final Object OWNER = new Object();

    /** Eye at the origin (1.62 up); targets around it at assorted angles and distances. */
    private static final double[][] TARGETS = {
            {3, 1.0, 4}, {-6, 2.5, 1}, {0.5, 0.2, -5}, {-2, -1.0, -2}, {8, 4, -8}, {0.1, 1.62, 3}};

    @Test
    void convergesMonotonicallyWithoutOvershootBelowOneDegreePerTick() {
        for (double speed : new double[]{0.25, 0.5, 0.9}) {
            for (double[] t : TARGETS) {
                run(speed, t, 0, 0.0, 0.0);
                run(speed, t, 0, 37.0, -20.0);
            }
        }
    }

    @Test
    void jitterNeverCausesOvershootOrBacktracking() {
        for (double speed : new double[]{0.4, 0.95, 6.0}) {
            for (double[] t : TARGETS) {
                run(speed, t, 2.5, -120.0, 40.0);
            }
        }
    }

    /** Simulates aiming at one static synthetic position until within one GCD step. */
    private static void run(double speed, double[] target, double jitter, double startYaw, double startPitch) {
        double[] look = RotationMath.lookAt(0, 1.62, 0, target[0], target[1], target[2], new double[2]);
        double yaw = startYaw;
        double pitch = startPitch;
        RotationManager rm = new RotationManager();
        Random rng = new Random(42);
        double[] aim = new double[2];
        double prevYawErr = Math.abs(RotationMath.delta(yaw, look[0]));
        double prevPitchErr = Math.abs(look[1] - pitch);
        double yawSign = Math.signum(RotationMath.delta(yaw, look[0]));
        double pitchSign = Math.signum(look[1] - pitch);
        int maxTicks = (int) (400 / Math.min(speed, 1) / RotationMath.MIN_SPEED_FRACTION) + 1000;
        int ticks = 0;
        while ((prevYawErr >= GCD || prevPitchErr >= GCD) && ticks++ < maxTicks) {
            AimController.jitteredTarget(yaw, pitch, look[0], look[1], jitter, rng::nextGaussian, aim);
            rm.request(OWNER, 1, aim[0], aim[1], speed, speed, Easing.EASE_OUT_CUBIC, RotationManager.Mode.CLIENT, 2);
            assertTrue(rm.update(yaw, pitch, GCD) || (prevYawErr < GCD && prevPitchErr < GCD) || jitter > 0);
            double stepYaw = rm.serverYaw() - yaw;
            double stepPitch = rm.serverPitch() - pitch;
            // GCD-correct: every step is a whole number of mouse pixels.
            assertEquals(0, stepYaw / GCD - Math.rint(stepYaw / GCD), 1e-6, "yaw step not GCD-aligned");
            assertEquals(0, stepPitch / GCD - Math.rint(stepPitch / GCD), 1e-6, "pitch step not GCD-aligned");
            // Never snaps: a step never exceeds speed (or one pixel, when speed is below a pixel).
            assertTrue(Math.abs(stepYaw) <= Math.max(speed, GCD) + 1e-9, "yaw step " + stepYaw);
            assertTrue(Math.abs(stepPitch) <= Math.max(speed, GCD) + 1e-9, "pitch step " + stepPitch);
            yaw = rm.serverYaw();
            pitch = rm.serverPitch();
            double yawErr = Math.abs(RotationMath.delta(yaw, look[0]));
            double pitchErr = Math.abs(look[1] - pitch);
            assertTrue(yawErr <= prevYawErr + 1e-9, "yaw error grew: " + prevYawErr + " -> " + yawErr);
            assertTrue(pitchErr <= prevPitchErr + 1e-9, "pitch error grew: " + prevPitchErr + " -> " + pitchErr);
            // No overshoot: the remaining angle never changes sign.
            double ys = Math.signum(RotationMath.delta(yaw, look[0]));
            double ps = Math.signum(look[1] - pitch);
            assertTrue(ys == 0 || ys == yawSign, "yaw overshot");
            assertTrue(ps == 0 || ps == pitchSign, "pitch overshot");
            prevYawErr = yawErr;
            prevPitchErr = pitchErr;
        }
        assertTrue(prevYawErr < GCD && prevPitchErr < GCD,
                "did not converge at speed " + speed + ": " + prevYawErr + ", " + prevPitchErr);
    }

    @Test
    void clientModeFollowsTheMouseInsteadOfFightingIt() {
        RotationManager rm = new RotationManager();
        rm.request(OWNER, 1, 90, 0, 5, 5, Easing.LINEAR, RotationManager.Mode.CLIENT, 2);
        rm.update(0, 0, GCD);
        double afterFirst = rm.serverYaw();
        // The player flicked the mouse by +30 between ticks: the next step starts from there.
        rm.request(OWNER, 1, 90, 0, 5, 5, Easing.LINEAR, RotationManager.Mode.CLIENT, 2);
        rm.update(afterFirst + 30, 0, GCD);
        assertTrue(rm.serverYaw() > afterFirst + 30, "step continued from the mouse position");
        assertTrue(rm.serverYaw() <= afterFirst + 30 + 5 + 1e-9);
    }

    @Test
    void jitteredTargetStaysBetweenCurrentAndTarget() {
        Random rng = new Random(7);
        double[] out = new double[2];
        for (int i = 0; i < 2000; i++) {
            double yaw = rng.nextDouble() * 720 - 360;
            double pitch = rng.nextDouble() * 180 - 90;
            double ty = rng.nextDouble() * 360 - 180;
            double tp = rng.nextDouble() * 180 - 90;
            AimController.jitteredTarget(yaw, pitch, ty, tp, 8, rng::nextGaussian, out);
            double rem = RotationMath.delta(yaw, ty);
            double got = out[0] - yaw;
            assertTrue(rem >= 0 ? got >= -1e-9 && got <= rem + 1e-9 : got <= 1e-9 && got >= rem - 1e-9);
            double remP = tp - pitch;
            double gotP = out[1] - pitch;
            assertTrue(remP >= 0 ? gotP >= -1e-9 && gotP <= remP + 1e-9 : gotP <= 1e-9 && gotP >= remP - 1e-9);
        }
        // No jitter within a degree of the target.
        AimController.jitteredTarget(0, 0, 0.8, -0.5, 50, () -> 3.0, out);
        assertEquals(0.8, out[0], 1e-9);
        assertEquals(-0.5, out[1], 1e-9);
    }

    @Test
    void aimPoints() {
        double[] o = new double[3];
        AimController.aimPoint(AimController.AimPoint.EYES, 0, 1.62, 0, -0.3, 0, 4.7, 0.3, 1.8, 5.3, o);
        assertArrayEquals(new double[]{0, 1.62, 5}, o, 1e-9);
        AimController.aimPoint(AimController.AimPoint.CHEST, 0, 1.62, 0, -0.3, 0, 4.7, 0.3, 1.8, 5.3, o);
        assertEquals(1.17, o[1], 1e-9);
        // Nearest point: clamped toward the eye, inset from the edge.
        AimController.aimPoint(AimController.AimPoint.NEAREST, 0, 5, 0, -0.3, 0, 4.7, 0.3, 1.8, 5.3, o);
        assertArrayEquals(new double[]{0, 1.72, 4.78}, o, 1e-9);
    }

    @Test
    void rayCheck() {
        // Looking straight +Z (yaw 0) at a box 5 blocks ahead.
        assertTrue(AimController.rayHits(0, 1.62, 0, 0, 0, 6, -0.3, 0, 4.7, 0.3, 1.8, 5.3));
        assertFalse(AimController.rayHits(0, 1.62, 0, 0, 0, 4, -0.3, 0, 4.7, 0.3, 1.8, 5.3), "out of range");
        assertFalse(AimController.rayHits(0, 1.62, 0, 30, 0, 6, -0.3, 0, 4.7, 0.3, 1.8, 5.3), "looking away");
        assertFalse(AimController.rayHits(0, 1.62, 0, 180, 0, 6, -0.3, 0, 4.7, 0.3, 1.8, 5.3), "behind");
    }

    @Test
    void smootherSpreadsATickAcrossFramesExactly() {
        CameraSmoother s = new CameraSmoother();
        double[] f = new double[2];
        s.submit(10 * GCD + 0.01, -4 * GCD, 0);
        double sumY = 0;
        double sumP = 0;
        for (long t = 5_000_000L; t <= CameraSmoother.TICK_NANOS; t += 5_000_000L) {
            s.frame(t, GCD, f);
            if (t < CameraSmoother.TICK_NANOS) {
                assertEquals(0, f[0] / GCD - Math.rint(f[0] / GCD), 1e-6, "mid-tick frames are whole pixels");
            }
            assertTrue(Math.abs(f[0]) <= 2 * GCD + 0.011, "no frame jumps");
            sumY += f[0];
            sumP += f[1];
        }
        assertEquals(10 * GCD + 0.01, sumY, 1e-9);
        assertEquals(-4 * GCD, sumP, 1e-9);
        assertEquals(0, s.pendingYaw(), 1e-12);
    }

    @Test
    void smootherKeepsUnappliedTurnAtLowFrameRates() {
        CameraSmoother s = new CameraSmoother();
        double[] f = new double[2];
        s.submit(3, 0, 0);
        s.frame(10_000_000L, 0, f); // 20% of the tick
        assertEquals(0.6, f[0], 1e-9);
        s.submit(3, 0, 20_000_000L); // next tick arrives early: 2.4 still pending
        assertEquals(5.4, s.pendingYaw(), 1e-9);
        s.frame(20_000_000L + CameraSmoother.TICK_NANOS, 0, f);
        assertEquals(5.4, f[0], 1e-9);
        assertEquals(0, s.pendingYaw(), 1e-12);
    }
}
