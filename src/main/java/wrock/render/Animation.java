package wrock.render;

import wrock.util.Easing;

import java.util.function.LongSupplier;

/**
 * A delta-time animated value. Two modes:
 * <ul>
 *   <li><b>Eased</b> ({@link #eased}): each {@link #set} starts a tween from the current value to
 *   the target over a fixed duration with an {@link Easing} curve. Retargeting mid-flight starts
 *   from wherever the value is now, so there's never a jump.</li>
 *   <li><b>Spring</b> ({@link #spring}): a damped spring integrated with the real frame time
 *   (sub-stepped for stability), so it behaves the same at 30 or 300 FPS.</li>
 * </ul>
 * Reading {@link #get()} advances the animation. No allocation after construction.
 */
public final class Animation {
    private final LongSupplier clockNanos;
    private final boolean spring;
    private final long durationNanos;
    private final Easing easing;
    private final double stiffness;
    private final double damping;

    private double from;
    private double target;
    private double value;
    private double velocity;
    private long startNanos;
    private long lastNanos;

    private Animation(LongSupplier clock, boolean spring, long durationNanos, Easing easing, double stiffness,
                      double damping, double initial) {
        this.clockNanos = clock;
        this.spring = spring;
        this.durationNanos = Math.max(1, durationNanos);
        this.easing = easing;
        this.stiffness = stiffness;
        this.damping = damping;
        this.from = this.target = this.value = initial;
        this.startNanos = this.lastNanos = clock.getAsLong();
    }

    /** Tween over {@code durationMs} with {@code easing}. */
    public static Animation eased(double initial, long durationMs, Easing easing) {
        return new Animation(System::nanoTime, false, durationMs * 1_000_000L, easing, 0, 0, initial);
    }

    /** Damped spring; e.g. stiffness 180, damping 22 is snappy without much bounce. */
    public static Animation spring(double initial, double stiffness, double damping) {
        return new Animation(System::nanoTime, true, 1, Easing.LINEAR, stiffness, damping, initial);
    }

    /** Test factory with an injectable nanosecond clock. */
    public static Animation eased(double initial, long durationMs, Easing easing, LongSupplier clockNanos) {
        return new Animation(clockNanos, false, durationMs * 1_000_000L, easing, 0, 0, initial);
    }

    /** Test factory with an injectable nanosecond clock. */
    public static Animation spring(double initial, double stiffness, double damping, LongSupplier clockNanos) {
        return new Animation(clockNanos, true, 1, Easing.LINEAR, stiffness, damping, initial);
    }

    /** Animates toward {@code newTarget}. Setting the same target again is a no-op. */
    public Animation set(double newTarget) {
        if (newTarget == target) {
            return this;
        }
        double now = get();
        from = now;
        target = newTarget;
        startNanos = clockNanos.getAsLong();
        return this;
    }

    /** Jumps to {@code v} with no animation. */
    public Animation snap(double v) {
        from = target = value = v;
        velocity = 0;
        startNanos = lastNanos = clockNanos.getAsLong();
        return this;
    }

    /** @return the current value (advances the animation) */
    public double get() {
        long now = clockNanos.getAsLong();
        if (spring) {
            double dt = Math.min(0.1, (now - lastNanos) / 1e9);
            lastNanos = now;
            // Semi-implicit Euler in <= 4 ms sub-steps keeps stiff springs stable.
            int steps = Math.max(1, (int) Math.ceil(dt / 0.004));
            double h = dt / steps;
            for (int i = 0; i < steps; i++) {
                double accel = -stiffness * (value - target) - damping * velocity;
                velocity += accel * h;
                value += velocity * h;
            }
            if (Math.abs(value - target) < 1e-4 && Math.abs(velocity) < 1e-3) {
                value = target;
                velocity = 0;
            }
            return value;
        }
        double t = (now - startNanos) / (double) durationNanos;
        value = t >= 1 ? target : from + (target - from) * Easing.clamped(easing, t);
        return value;
    }

    /** @return {@link #get()} as a float */
    public float getFloat() { return (float) get(); }

    public double target() { return target; }

    /** @return whether the value has reached the target */
    public boolean isDone() {
        get();
        return value == target;
    }
}
