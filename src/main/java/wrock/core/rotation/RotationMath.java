package wrock.core.rotation;

import wrock.util.Easing;

/**
 * Pure rotation math, no Minecraft classes, so it can be unit-tested.
 *
 * <h2>GCD quantization</h2>
 * Vanilla turns the camera by {@code pixels * f * 0.15} degrees, where
 * {@code f = (s * 0.6 + 0.2)^3 * 8} and {@code s} is the sensitivity option
 * ({@code MouseHandler.turnPlayer} + {@code Entity.turn}, verified in 1.21.11). Real mouse input
 * therefore only produces rotation deltas that are whole multiples of that step. Every delta
 * this class produces is snapped to a whole multiple too, rounded <em>toward zero</em> so a
 * step can never overshoot its target.
 */
public final class RotationMath {
    /** Below this remaining angle (degrees) the easing curve starts slowing the turn. */
    public static final double RAMP_DEGREES = 30.0;
    /** The slowest an eased step gets, as a fraction of full speed, so the turn always finishes. */
    public static final double MIN_SPEED_FRACTION = 0.12;

    private RotationMath() {
    }

    /** @return {@code deg} wrapped into [-180, 180) */
    public static double wrap(double deg) {
        double d = deg % 360.0;
        if (d >= 180.0) {
            d -= 360.0;
        } else if (d < -180.0) {
            d += 360.0;
        }
        return d;
    }

    /** @return shortest signed angle from {@code from} to {@code to}, in [-180, 180) */
    public static double delta(double from, double to) {
        return wrap(to - from);
    }

    /** @return the degrees-per-mouse-pixel step for a sensitivity option value in [0, 1] */
    public static double gcd(double sensitivity) {
        // Mirror vanilla's float arithmetic.
        float s = (float) sensitivity;
        double e = s * 0.6F + 0.2F;
        double f = e * e * e * 8.0;
        return f * 0.15F;
    }

    /** Snaps {@code delta} to a whole multiple of {@code gcd}, rounding toward zero. */
    public static double quantize(double delta, double gcd) {
        if (gcd <= 0) {
            return delta;
        }
        double steps = delta / gcd;
        return (steps >= 0 ? Math.floor(steps + 1e-9) : Math.ceil(steps - 1e-9)) * gcd;
    }

    /**
     * One eased, speed-limited, GCD-snapped step from {@code current} toward {@code target}
     * on one axis.
     *
     * @param remaining signed remaining angle ({@link #delta} for yaw, plain difference for pitch)
     * @param maxSpeed  degrees per tick at full speed (&gt; 0)
     * @param curve     falloff over the last {@link #RAMP_DEGREES}
     * @return the signed step; never longer than {@code |remaining|}; 0 once within one GCD step
     */
    public static double step(double remaining, double maxSpeed, Easing curve, double gcd) {
        double abs = Math.abs(remaining);
        if (abs < 1e-9 || maxSpeed <= 0) {
            return 0;
        }
        double scale = Math.max(MIN_SPEED_FRACTION, Easing.clamped(curve, abs / RAMP_DEGREES));
        double magnitude = Math.min(abs, maxSpeed * scale);
        double quantized = quantize(Math.copySign(magnitude, remaining), gcd);
        if (quantized == 0 && abs >= gcd && gcd > 0) {
            // Eased step shorter than one mouse pixel but the target is at least a pixel away:
            // move exactly one pixel so slow speeds still converge.
            quantized = Math.copySign(gcd, remaining);
        }
        return quantized;
    }

    /** Clamps pitch to the vanilla range. */
    public static double clampPitch(double pitch) {
        return Math.max(-90.0, Math.min(90.0, pitch));
    }

    /**
     * Yaw and pitch (degrees, Minecraft convention) that look from the eye position at a point.
     *
     * @return {@code {yaw, pitch}}
     */
    public static double[] lookAt(double eyeX, double eyeY, double eyeZ, double x, double y, double z, double[] out) {
        double dx = x - eyeX;
        double dy = y - eyeY;
        double dz = z - eyeZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        out[0] = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        out[1] = clampPitch(-Math.toDegrees(Math.atan2(dy, horizontal)));
        return out;
    }

    /**
     * Angle (degrees, 0..180) between the look direction and the direction to a point. Used for
     * FOV cones.
     */
    public static double angleTo(double yaw, double pitch, double eyeX, double eyeY, double eyeZ,
                                 double x, double y, double z) {
        double dx = x - eyeX;
        double dy = y - eyeY;
        double dz = z - eyeZ;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-9) {
            return 0;
        }
        double yr = Math.toRadians(yaw);
        double pr = Math.toRadians(pitch);
        // Minecraft look vector: x = -sin(yaw)cos(pitch), y = -sin(pitch), z = cos(yaw)cos(pitch)
        double lx = -Math.sin(yr) * Math.cos(pr);
        double ly = -Math.sin(pr);
        double lz = Math.cos(yr) * Math.cos(pr);
        double cos = (lx * dx + ly * dy + lz * dz) / len;
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cos))));
    }
}
