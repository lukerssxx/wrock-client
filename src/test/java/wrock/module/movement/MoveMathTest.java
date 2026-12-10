package wrock.module.movement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MoveMathTest {
    private static final double EPS = 1e-9;

    @Test
    void forwardAtYawZeroIsPlusZ() {
        double[] d = MoveMath.direction(0, 1, 0, 1);
        assertEquals(0, d[0], EPS);
        assertEquals(1, d[1], EPS);
    }

    @Test
    void forwardAtYaw90IsMinusX() {
        double[] d = MoveMath.direction(0, 1, 90, 2);
        assertEquals(-2, d[0], EPS);
        assertEquals(0, d[1], EPS);
    }

    @Test
    void strafeLeftAtYawZeroIsPlusX() {
        // Vanilla: positive strafe (A key) at yaw 0 moves toward +X.
        double[] d = MoveMath.direction(1, 0, 0, 1);
        assertEquals(1, d[0], EPS);
        assertEquals(0, d[1], EPS);
    }

    @Test
    void diagonalIsNotFaster() {
        double[] d = MoveMath.direction(1, 1, 37, 1.5);
        assertEquals(1.5, Math.hypot(d[0], d[1]), EPS);
    }

    @Test
    void slowInputStaysSlow() {
        // Sneaking scales input below 1; that must not be normalized back up.
        double[] d = MoveMath.direction(0, 0.3, 0, 1);
        assertEquals(0.3, Math.hypot(d[0], d[1]), EPS);
    }

    @Test
    void noInputNoMove() {
        assertArrayEquals(new double[]{0, 0}, MoveMath.direction(0, 0, 123, 5), EPS);
    }

    @Test
    void verticalKeys() {
        assertEquals(0.5, MoveMath.vertical(true, false, 0.5), EPS);
        assertEquals(-0.5, MoveMath.vertical(false, true, 0.5), EPS);
        assertEquals(0, MoveMath.vertical(true, true, 0.5), EPS);
        assertEquals(0, MoveMath.vertical(false, false, 0.5), EPS);
    }

    @Test
    void noFallFlagsOnlyRealFalls() {
        assertTrue(MoveMath.noFallShouldFlag(2.5, -0.6, false, 2));
        assertFalse(MoveMath.noFallShouldFlag(1.0, -0.4, false, 2), "short hop");
        assertFalse(MoveMath.noFallShouldFlag(5.0, 0.1, false, 2), "moving up");
        assertFalse(MoveMath.noFallShouldFlag(5.0, -0.6, true, 2), "elytra");
    }
}
