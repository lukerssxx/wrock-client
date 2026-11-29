package wrock.core.combat;

import wrock.core.rotation.RotationMath;

import java.util.function.DoubleSupplier;

/**
 * Aim math for client-side aiming (aim point, humanized target angle, ray check). Plain Java (no Minecraft types), so the
 * convergence guarantees are unit-tested.
 *
 * <p>The motion itself (speed limit, easing near the target, GCD snapping, never overshooting)
 * is {@link RotationMath#step} inside the RotationManager. This class picks <i>where</i> to aim:
 * the point on the hitbox, and a humanized (jittered) target angle that is always between the
 * current rotation and the real target. Jitter can slow the turn down but can never push it past
 * the target, so convergence stays monotonic.</p>
 */
public final class AimController {
    /** Where on the hitbox to aim. */
    public enum AimPoint { EYES, CHEST, NEAREST }

    /** Eye height as a fraction of hitbox height (players: 1.62 / 1.8). */
    static final double EYE_FRACTION = 0.9;
    static final double CHEST_FRACTION = 0.65;
    /** Keeps NEAREST off the very edge of the box, so the aim ray doesn't graze past it. */
    static final double EDGE_INSET = 0.08;

    private AimController() {
    }

    /**
     * The point to aim at on a hitbox.
     *
     * @return {@code out} = {@code {x, y, z}}
     */
    public static double[] aimPoint(AimPoint p, double eyeX, double eyeY, double eyeZ,
                                    double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                                    double[] out) {
        double cx = (minX + maxX) * 0.5;
        double cz = (minZ + maxZ) * 0.5;
        double h = maxY - minY;
        switch (p) {
            case EYES -> {
                out[0] = cx;
                out[1] = minY + h * EYE_FRACTION;
                out[2] = cz;
            }
            case CHEST -> {
                out[0] = cx;
                out[1] = minY + h * CHEST_FRACTION;
                out[2] = cz;
            }
            case NEAREST -> {
                out[0] = clampInset(eyeX, minX, maxX);
                out[1] = clampInset(eyeY, minY, maxY);
                out[2] = clampInset(eyeZ, minZ, maxZ);
            }
        }
        return out;
    }

    private static double clampInset(double v, double min, double max) {
        double inset = Math.min(EDGE_INSET, (max - min) * 0.25);
        return Math.max(min + inset, Math.min(max - inset, v));
    }

    /**
     * A humanized target: the real target plus gaussian noise, scaled down as the aim closes in
     * (none within one degree), then clamped so it never lies beyond the real target on either
     * axis.
     *
     * @param jitter   noise standard deviation in degrees at a distance of 30 degrees or more
     * @param gaussian standard-normal samples
     * @return {@code out} = {@code {yaw, pitch}}
     */
    public static double[] jitteredTarget(double yaw, double pitch, double targetYaw, double targetPitch,
                                          double jitter, DoubleSupplier gaussian, double[] out) {
        double remYaw = RotationMath.delta(yaw, targetYaw);
        double remPitch = targetPitch - pitch;
        if (jitter > 0) {
            remYaw = clampToward(remYaw + noise(remYaw, jitter, gaussian), remYaw);
            remPitch = clampToward(remPitch + noise(remPitch, jitter, gaussian), remPitch);
        }
        out[0] = yaw + remYaw;
        out[1] = RotationMath.clampPitch(pitch + remPitch);
        return out;
    }

    private static double noise(double remaining, double jitter, DoubleSupplier gaussian) {
        double scale = Math.min(1.0, Math.max(0.0, (Math.abs(remaining) - 1.0) / RotationMath.RAMP_DEGREES));
        return gaussian.getAsDouble() * jitter * scale;
    }

    /** Clamps {@code value} into [0, remaining] (or [remaining, 0]). */
    static double clampToward(double value, double remaining) {
        return remaining >= 0 ? Math.max(0, Math.min(remaining, value)) : Math.min(0, Math.max(remaining, value));
    }

    /**
     * @return whether a ray from the eye along (yaw, pitch) passes through the box within
     *         {@code range} (a "raycast check" before acting on a target)
     */
    public static boolean rayHits(double eyeX, double eyeY, double eyeZ, double yaw, double pitch, double range,
                                  double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double yr = Math.toRadians(yaw);
        double pr = Math.toRadians(pitch);
        double dx = -Math.sin(yr) * Math.cos(pr);
        double dy = -Math.sin(pr);
        double dz = Math.cos(yr) * Math.cos(pr);
        double tMin = 0;
        double tMax = range;
        double[] o = {eyeX, eyeY, eyeZ};
        double[] d = {dx, dy, dz};
        double[] lo = {minX, minY, minZ};
        double[] hi = {maxX, maxY, maxZ};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) {
                if (o[i] < lo[i] || o[i] > hi[i]) {
                    return false;
                }
                continue;
            }
            double t1 = (lo[i] - o[i]) / d[i];
            double t2 = (hi[i] - o[i]) / d[i];
            tMin = Math.max(tMin, Math.min(t1, t2));
            tMax = Math.min(tMax, Math.max(t1, t2));
            if (tMin > tMax) {
                return false;
            }
        }
        return true;
    }
}
