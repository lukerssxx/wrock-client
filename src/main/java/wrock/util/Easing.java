package wrock.util;

/**
 * Easing curves over t in [0, 1], with f(0) = 0 and f(1) = 1. Used by the RotationManager
 * (speed falloff near the target) and the UI animations.
 */
@FunctionalInterface
public interface Easing {
    double apply(double t);

    Easing LINEAR = t -> t;
    Easing EASE_OUT_CUBIC = t -> 1 - Math.pow(1 - t, 3);
    Easing EASE_IN_OUT_QUINT = t -> t < 0.5 ? 16 * t * t * t * t * t : 1 - Math.pow(-2 * t + 2, 5) / 2;
    Easing EASE_OUT_QUAD = t -> 1 - (1 - t) * (1 - t);
    /** Slightly underdamped spring settling at 1 (overshoots once, then settles). */
    Easing SPRING = t -> {
        if (t <= 0) {
            return 0;
        }
        if (t >= 1) {
            return 1;
        }
        return 1 - Math.exp(-6 * t) * Math.cos(9 * t);
    };

    /** Clamps t to [0, 1] before applying. */
    static double clamped(Easing e, double t) {
        return e.apply(Math.max(0, Math.min(1, t)));
    }

    /** Named curves for {@code EnumSetting}s. */
    enum Curve {
        LINEAR(Easing.LINEAR),
        EASE_OUT_QUAD(Easing.EASE_OUT_QUAD),
        EASE_OUT_CUBIC(Easing.EASE_OUT_CUBIC),
        EASE_IN_OUT_QUINT(Easing.EASE_IN_OUT_QUINT);

        private final Easing easing;

        Curve(Easing easing) {
            this.easing = easing;
        }

        public Easing easing() { return easing; }
    }
}
