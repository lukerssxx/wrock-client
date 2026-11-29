package wrock.render;

import org.joml.Matrix3x2f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Geometry checks for the rounded-rectangle perimeter that fills and outlines are built from. */
class ShapeStateTest {
    private static ShapeState shape(float x, float y, float w, float h, float r) {
        return new ShapeState(ShapeState.Kind.FILL, new Matrix3x2f(), x, y, w, h, r, 0, -1, -1, null);
    }

    @Test
    void perimeterStaysInBoundsAndHitsAllFourEdges() {
        ShapeState s = shape(10, 20, 100, 40, 6);
        int n = s.perimeterPoints();
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            float px = s.pointX(i), py = s.pointY(i);
            assertTrue(px >= 10 - 1e-4 && px <= 110 + 1e-4, "x out of bounds: " + px);
            assertTrue(py >= 20 - 1e-4 && py <= 60 + 1e-4, "y out of bounds: " + py);
            minX = Math.min(minX, px);
            maxX = Math.max(maxX, px);
            minY = Math.min(minY, py);
            maxY = Math.max(maxY, py);
        }
        assertEquals(10, minX, 1e-4);
        assertEquals(110, maxX, 1e-4);
        assertEquals(20, minY, 1e-4);
        assertEquals(60, maxY, 1e-4);
    }

    @Test
    void perimeterIsClockwiseOnScreenAndConvex() {
        // y-down screen: clockwise means positive shoelace area.
        ShapeState s = shape(0, 0, 50, 30, 8);
        int n = s.perimeterPoints();
        double area = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area += s.pointX(i) * s.pointY(j) - s.pointX(j) * s.pointY(i);
        }
        assertTrue(area > 0, "perimeter must be clockwise on screen (y down)");
        // Area close to the rounded-rect area: w*h - (4 - pi) r^2.
        double expected = 50 * 30 - (4 - Math.PI) * 64;
        assertEquals(expected, area / 2, expected * 0.02);
        // Convex: every turn has the same sign.
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n, k = (i + 2) % n;
            double cross = (s.pointX(j) - s.pointX(i)) * (s.pointY(k) - s.pointY(j))
                    - (s.pointY(j) - s.pointY(i)) * (s.pointX(k) - s.pointX(j));
            assertTrue(cross >= -1e-3, "concave turn at " + i);
        }
    }

    @Test
    void radiusClampedToHalfTheShortSide() {
        ShapeState s = shape(0, 0, 20, 10, 50);
        double area = 0;
        int n = s.perimeterPoints();
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area += s.pointX(i) * s.pointY(j) - s.pointX(j) * s.pointY(i);
        }
        // r clamped to 5: pill shape area = 20*10 - (4 - pi) * 25
        assertEquals(200 - (4 - Math.PI) * 25, area / 2, 3);
    }

    @Test
    void colorLerp() {
        assertEquals(0xFF000000, ShapeState.lerpColor(0xFF000000, 0xFFFFFFFF, 0));
        assertEquals(0xFFFFFFFF, ShapeState.lerpColor(0xFF000000, 0xFFFFFFFF, 1));
        assertEquals(0x80808080, ShapeState.lerpColor(0x00000000, 0xFFFFFFFF, 0.5f) & 0xFFFFFFFF, "rounding");
    }
}
