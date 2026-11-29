package wrock.render;

import org.junit.jupiter.api.Test;
import wrock.util.Easing;

import static org.junit.jupiter.api.Assertions.*;

class AnimationTest {
    long now;

    @Test
    void easedReachesTargetOnTimeAndRetargetsWithoutJump() {
        Animation a = Animation.eased(0, 200, Easing.EASE_OUT_CUBIC, () -> now);
        a.set(1);
        assertEquals(0, a.get(), 1e-9);
        now += 100_000_000; // 100 ms
        double mid = a.get();
        assertTrue(mid > 0.5 && mid < 1, "ease-out passes halfway early");
        // Retarget mid-flight: continues from the current value, no jump.
        a.set(0);
        assertEquals(mid, a.get(), 1e-9);
        now += 200_000_000;
        assertEquals(0, a.get(), 1e-9);
        assertTrue(a.isDone());
    }

    @Test
    void sameTargetIsNoOp() {
        Animation a = Animation.eased(0, 100, Easing.LINEAR, () -> now);
        a.set(1);
        now += 50_000_000;
        a.set(1); // must not restart the tween
        assertEquals(0.5, a.get(), 1e-9);
    }

    @Test
    void springSettlesAndIsFrameRateIndependent() {
        double fast = runSpring(1_000_000_000L / 300);
        double slow = runSpring(1_000_000_000L / 30);
        assertEquals(1.0, fast, 1e-3);
        assertEquals(1.0, slow, 1e-3);
        Animation a = Animation.spring(0, 180, 22, () -> now);
        a.set(1);
        now += 1_000_000_000L / 60 * 3;
        // Both sampled at exactly t = 100 ms: 30 frames at 300 FPS vs 3 frames at 30 FPS.
        double early300 = sample(100_000_000L / 30, 30);
        double early30 = sample(100_000_000L / 3, 3);
        assertEquals(early300, early30, 0.03, "same position after 100 ms at 300 vs 30 FPS");
    }

    private double runSpring(long frameNanos) {
        long[] t = {0};
        Animation a = Animation.spring(0, 180, 22, () -> t[0]);
        a.set(1);
        for (int i = 0; i < 2_000_000_000L / frameNanos; i++) {
            t[0] += frameNanos;
            a.get();
        }
        return a.get();
    }

    private double sample(long frameNanos, int frames) {
        long[] t = {0};
        Animation a = Animation.spring(0, 180, 22, () -> t[0]);
        a.set(1);
        for (int i = 0; i < frames; i++) {
            t[0] += frameNanos;
            a.get();
        }
        return a.get();
    }

    @Test
    void snapJumps() {
        Animation a = Animation.eased(0, 100, Easing.LINEAR, () -> now);
        a.set(5);
        a.snap(3);
        assertEquals(3, a.get());
        assertTrue(a.isDone());
    }
}
