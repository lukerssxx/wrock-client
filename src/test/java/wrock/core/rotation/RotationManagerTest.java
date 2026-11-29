package wrock.core.rotation;

import org.junit.jupiter.api.Test;
import wrock.util.Easing;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class RotationManagerTest {
    static final double GCD = RotationMath.gcd(0.5);
    final Object aim = "aim";
    final Object aura = "aura";

    @Test
    void idleFollowsPlayerAndSendsNothing() {
        RotationManager rm = new RotationManager();
        assertFalse(rm.update(12, 5, GCD));
        assertTrue(rm.isIdle());
        assertEquals(12, rm.serverYaw());
    }

    /**
     * AimAssist acceptance test from the spec: synthetic targets, speed &lt; 1 deg/tick. The server
     * rotation must approach the target monotonically on both axes, never overshoot it, and stay
     * on the mouse GCD grid relative to where it started.
     */
    @Test
    void convergesMonotonicallyWithoutOvershootAtLowSpeed() {
        Random rnd = new Random(42);
        for (int trial = 0; trial < 200; trial++) {
            RotationManager rm = new RotationManager();
            double playerYaw = rnd.nextDouble() * 720 - 360;
            double playerPitch = rnd.nextDouble() * 120 - 60;
            // Synthetic target position around the player.
            double[] look = RotationMath.lookAt(0, 1.62, 0,
                    rnd.nextDouble() * 20 - 10, rnd.nextDouble() * 6 - 2, rnd.nextDouble() * 20 - 10, new double[2]);
            double speed = 0.2 + rnd.nextDouble() * 0.75; // < 1 deg/tick
            double prevYawErr = Double.MAX_VALUE;
            double prevPitchErr = Double.MAX_VALUE;
            double startYaw = playerYaw;
            double startPitch = playerPitch;
            double yawSign = Math.signum(RotationMath.delta(playerYaw, look[0]));
            double pitchSign = Math.signum(look[1] - playerPitch);
            for (int tick = 0; tick < 2000; tick++) {
                rm.request(aim, 1, look[0], look[1], speed, speed, Easing.EASE_OUT_CUBIC, RotationManager.Mode.SILENT, 2);
                rm.update(playerYaw, playerPitch, GCD);
                double yawErr = RotationMath.delta(rm.serverYaw(), look[0]);
                double pitchErr = look[1] - rm.serverPitch();
                assertTrue(Math.abs(yawErr) <= prevYawErr + 1e-9, "yaw error grew");
                assertTrue(Math.abs(pitchErr) <= prevPitchErr + 1e-9, "pitch error grew");
                // No overshoot: the remaining error never changes sign.
                assertTrue(yawErr * yawSign >= -1e-9, "yaw overshoot");
                assertTrue(pitchErr * pitchSign >= -1e-9, "pitch overshoot");
                prevYawErr = Math.abs(yawErr);
                prevPitchErr = Math.abs(pitchErr);
                double gy = (rm.serverYaw() - startYaw) / GCD;
                double gp = (rm.serverPitch() - startPitch) / GCD;
                assertEquals(Math.round(gy), gy, 1e-5, "yaw off GCD grid");
                if (Math.abs(rm.serverPitch()) < 90) {
                    assertEquals(Math.round(gp), gp, 1e-5, "pitch off GCD grid");
                }
            }
            assertTrue(prevYawErr < GCD + 1e-9, "did not converge in yaw: " + prevYawErr);
            assertTrue(prevPitchErr < GCD + 1e-9, "did not converge in pitch: " + prevPitchErr);
        }
    }

    @Test
    void neverSnapsPerTickSpeedRespected() {
        RotationManager rm = new RotationManager();
        double prev = 0;
        for (int i = 0; i < 40; i++) {
            rm.request(aim, 1, 170, 0, 10, 10, Easing.LINEAR, RotationManager.Mode.SILENT, 2);
            rm.update(0, 0, GCD);
            assertTrue(Math.abs(rm.serverYaw() - prev) <= 10 + 1e-9, "step larger than speed");
            prev = rm.serverYaw();
        }
        assertEquals(170, rm.serverYaw(), GCD);
    }

    @Test
    void higherPriorityWinsAndTiesGoToMostRecent() {
        RotationManager rm = new RotationManager();
        rm.request(aim, 1, 10, 0, 180);
        rm.request(aura, 5, 20, 0, 180);
        rm.update(0, 0, GCD);
        assertTrue(rm.isActive(aura));
        rm.request(aim, 5, 30, 0, 180); // same priority, refreshed later
        rm.update(0, 0, GCD);
        assertTrue(rm.isActive(aim));
    }

    @Test
    void requestsExpireAndRotationEasesBack() {
        RotationManager rm = new RotationManager();
        rm.setReturnSpeed(20);
        for (int i = 0; i < 20; i++) {
            rm.request(aim, 1, 90, 30, 180);
            rm.update(0, 0, GCD);
        }
        assertEquals(90, rm.serverYaw(), GCD);
        // Stop refreshing: request lasts DEFAULT_HOLD_TICKS, then return without snapping.
        double prev = rm.serverYaw();
        int ticks = 0;
        while (!rm.isIdle() && ticks++ < 100) {
            rm.update(0, 0, GCD);
            assertTrue(Math.abs(rm.serverYaw() - prev) <= 20 + 1e-9, "snap on release");
            prev = rm.serverYaw();
        }
        assertTrue(rm.isIdle());
        assertEquals(0, rm.serverYaw());
        assertFalse(rm.update(0, 0, GCD));
    }

    @Test
    void releaseDropsImmediately() {
        RotationManager rm = new RotationManager();
        rm.request(aim, 1, 90, 0, 180);
        rm.update(0, 0, GCD);
        rm.release(aim);
        assertNull(rm.active());
        rm.update(0, 0, GCD);
        assertNull(rm.active());
    }

    @Test
    void yawStaysContinuousWithUnwrappedPlayerYaw() {
        RotationManager rm = new RotationManager();
        double playerYaw = 3600 + 10; // ten full turns
        for (int i = 0; i < 30; i++) {
            rm.request(aim, 1, -10, 0, 5);
            rm.update(playerYaw, 0, GCD);
            assertTrue(Math.abs(rm.serverYaw() - playerYaw) <= 180, "yaw jumped by a full turn");
        }
        assertEquals(0, RotationMath.delta(rm.serverYaw(), -10), GCD);
    }

    @Test
    void pitchClamped() {
        RotationManager rm = new RotationManager();
        for (int i = 0; i < 50; i++) {
            rm.request(aim, 1, 0, 140, 30);
            rm.update(0, 0, GCD);
        }
        assertTrue(rm.serverPitch() <= 90);
    }

    @Test
    void serverRotationResyncAndModes() {
        RotationManager rm = new RotationManager();
        rm.request(aim, 1, 50, 0, 180, 180, Easing.LINEAR, RotationManager.Mode.CLIENT, 2);
        rm.update(0, 0, GCD);
        assertEquals(RotationManager.Mode.CLIENT, rm.mode());
        rm.reset();
        rm.onServerRotation(123, 4);
        assertTrue(rm.isIdle());
        assertEquals(RotationManager.Mode.SILENT, rm.mode());
    }
}
