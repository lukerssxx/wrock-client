package wrock.core.rotation;

/**
 * Spreads a per-tick camera turn over the frames of that tick.
 *
 * <p>The local player's view rotation isn't interpolated (vanilla turns it per frame from the
 * mouse), so applying a whole tick's turn at once would step visibly 20 times a second. Instead
 * {@link #submit} records the tick's turn and each {@link #frame} applies the share that's due by
 * then, snapped to whole mouse-pixel (GCD) steps. The sub-pixel remainder carries to the next
 * frame. Anything not yet applied when the next tick submits is kept and reported through
 * {@link #pendingYaw()}/{@link #pendingPitch()}, so callers aim from where the camera is heading
 * and nothing is lost or doubled at low frame rates.</p>
 *
 * <p>Plain Java (time is passed in), so it's unit-tested without the game.</p>
 */
public final class CameraSmoother {
    /** One client tick in nanoseconds. */
    public static final long TICK_NANOS = 50_000_000L;

    private double totalYaw;
    private double totalPitch;
    private double appliedYaw;
    private double appliedPitch;
    private long startNanos;
    private boolean active;

    /** Starts a new tick's turn of (yaw, pitch) degrees, on top of whatever is still pending. */
    public void submit(double yaw, double pitch, long nowNanos) {
        double leftYaw = totalYaw - appliedYaw;
        double leftPitch = totalPitch - appliedPitch;
        totalYaw = leftYaw + yaw;
        totalPitch = leftPitch + pitch;
        appliedYaw = 0;
        appliedPitch = 0;
        startNanos = nowNanos;
        active = totalYaw != 0 || totalPitch != 0;
    }

    /**
     * The increment to apply this frame.
     *
     * @param gcd degrees per mouse pixel (0 = no snapping)
     * @param out receives {@code {yaw, pitch}} degrees to add to the camera
     * @return whether there is anything to apply
     */
    public boolean frame(long nowNanos, double gcd, double[] out) {
        out[0] = 0;
        out[1] = 0;
        if (!active) {
            return false;
        }
        double progress = Math.min(1.0, Math.max(0.0, (nowNanos - startNanos) / (double) TICK_NANOS));
        double wantYaw = totalYaw * progress - appliedYaw;
        double wantPitch = totalPitch * progress - appliedPitch;
        if (progress >= 1.0) {
            // Last share of the tick: apply the exact rest (already whole pixels if the input was).
            out[0] = wantYaw;
            out[1] = wantPitch;
            active = false;
        } else {
            out[0] = RotationMath.quantize(wantYaw, gcd);
            out[1] = RotationMath.quantize(wantPitch, gcd);
        }
        appliedYaw += out[0];
        appliedPitch += out[1];
        return out[0] != 0 || out[1] != 0;
    }

    /** @return yaw degrees submitted but not applied yet */
    public double pendingYaw() { return totalYaw - appliedYaw; }

    /** @return pitch degrees submitted but not applied yet */
    public double pendingPitch() { return totalPitch - appliedPitch; }

    /** Drops anything pending (world change, the camera was set by the server). */
    public void reset() {
        totalYaw = totalPitch = appliedYaw = appliedPitch = 0;
        active = false;
    }
}
