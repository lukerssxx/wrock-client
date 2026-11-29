package wrock.render;

import org.joml.Matrix4f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProjectionTest {
    @AfterEach
    void reset() {
        Projection.invalidate();
    }

    private static void lookNorth() {
        // Camera at (10, 64, 10); identity view rotation looks down -Z (OpenGL convention).
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(70), 16f / 9f, 0.05f, 1000f);
        Projection.capture(new Matrix4f(), proj, proj, 10, 64, 10, 0.5f);
    }

    @Test
    void centerProjectsToScreenCenterAndBehindIsRejected() {
        lookNorth();
        float[] out = new float[3];
        assertTrue(Projection.toScreen(10, 64, 0, 640, 360, out));
        assertEquals(320, out[0], 1e-3);
        assertEquals(180, out[1], 1e-3);
        assertFalse(Projection.toScreen(10, 64, 20, 640, 360, out), "behind the camera");
        assertTrue(Projection.toScreen(11, 64, 0, 640, 360, out));
        assertTrue(out[0] > 320, "+X is to the right");
        assertTrue(Projection.toScreen(10, 65, 0, 640, 360, out));
        assertTrue(out[1] < 180, "+Y is up (smaller GUI y)");
        float near = depth(10, 64, 5), far = depth(10, 64, -50);
        assertTrue(near < far, "depth grows with distance");
        assertEquals(0.5f, Projection.partialTick());
    }

    private static float depth(double x, double y, double z) {
        float[] o = new float[3];
        Projection.toScreen(x, y, z, 640, 360, o);
        return o[2];
    }

    @Test
    void frustumCulling() {
        lookNorth();
        assertTrue(Projection.visible(9, 63, -5, 11, 65, -3), "in front");
        assertFalse(Projection.visible(9, 63, 15, 11, 65, 17), "behind");
        assertFalse(Projection.visible(500, 63, -5, 501, 65, -4), "far off to the side");
        Projection.invalidate();
        assertTrue(Projection.visible(9, 63, 15, 11, 65, 17), "no matrices yet: don't cull");
    }
}
