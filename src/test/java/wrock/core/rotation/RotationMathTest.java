package wrock.core.rotation;

import org.junit.jupiter.api.Test;
import wrock.util.Easing;

import static org.junit.jupiter.api.Assertions.*;

class RotationMathTest {
    @Test
    void wrapAndDelta() {
        assertEquals(-180.0, RotationMath.wrap(180));
        assertEquals(170.0, RotationMath.wrap(-190));
        assertEquals(10.0, RotationMath.wrap(730));
        assertEquals(20.0, RotationMath.delta(350, 10), 1e-9);
        assertEquals(-20.0, RotationMath.delta(10, 350), 1e-9);
    }

    @Test
    void gcdMatchesVanillaFormula() {
        // sensitivity 0.5 (the 100% default): (0.5*0.6+0.2)^3*8*0.15 = 0.15
        assertEquals(0.15, RotationMath.gcd(0.5), 1e-6);
        assertTrue(RotationMath.gcd(1.0) > RotationMath.gcd(0.5));
        assertTrue(RotationMath.gcd(0.0) > 0);
    }

    @Test
    void quantizeRoundsTowardZero() {
        assertEquals(0.3, RotationMath.quantize(0.44, 0.15), 1e-9);
        assertEquals(-0.3, RotationMath.quantize(-0.44, 0.15), 1e-9);
        assertEquals(0.45, RotationMath.quantize(0.45, 0.15), 1e-9);
        assertEquals(0.0, RotationMath.quantize(0.1, 0.15), 1e-9);
    }

    @Test
    void stepNeverOvershootsAndIsGcdMultiple() {
        double gcd = RotationMath.gcd(0.37);
        for (double remaining = -179; remaining <= 179; remaining += 0.731) {
            for (double speed : new double[] {0.3, 0.8, 5, 40, 180}) {
                double s = RotationMath.step(remaining, speed, Easing.EASE_OUT_CUBIC, gcd);
                assertTrue(Math.abs(s) <= Math.abs(remaining) + 1e-9, "overshoot at " + remaining + "/" + speed);
                assertTrue(s == 0 || Math.signum(s) == Math.signum(remaining));
                double k = s / gcd;
                assertEquals(Math.round(k), k, 1e-6, "not a GCD multiple");
            }
        }
    }

    @Test
    void lookAtAndAngle() {
        double[] r = RotationMath.lookAt(0, 0, 0, 0, 0, 10, new double[2]);
        assertEquals(0.0, RotationMath.wrap(r[0]), 1e-9); // +Z is yaw 0
        assertEquals(0.0, r[1], 1e-9);
        RotationMath.lookAt(0, 0, 0, -10, 0, 0, r);
        assertEquals(90.0, RotationMath.wrap(r[0]), 1e-9); // -X is yaw 90
        RotationMath.lookAt(0, 0, 0, 0, 10, 0.0001, r);
        assertEquals(-90.0, r[1], 0.01); // straight up is pitch -90
        assertEquals(0.0, RotationMath.angleTo(0, 0, 0, 0, 0, 0, 0, 5), 1e-6);
        assertEquals(90.0, RotationMath.angleTo(0, 0, 0, 0, 0, 5, 0, 0), 1e-6);
        assertEquals(180.0, RotationMath.angleTo(0, 0, 0, 0, 0, 0, 0, -5), 1e-6);
    }
}
