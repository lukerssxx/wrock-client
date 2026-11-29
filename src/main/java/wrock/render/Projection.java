package wrock.render;

import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * The matrices the world was actually drawn with this frame (captured at
 * {@code LevelRenderer.renderLevel} HEAD by {@code LevelRendererMixin}): view rotation, the real
 * projection (FOV, view bobbing, nausea) and vanilla's culling projection.
 *
 * <p>Used for:</p>
 * <ul>
 *   <li>{@link #toScreen}: world point to GUI coordinates, so 2D overlays (nametags, 2D ESP,
 *   health bars, waypoint labels) line up exactly with the 3D scene, bobbing included.</li>
 *   <li>{@link #visible}: frustum culling against the same planes vanilla culls chunks with,
 *   using a cached {@link FrustumIntersection} (no per-test allocation).</li>
 * </ul>
 * World positions are taken relative to the camera before transforming, to keep float
 * precision far from the origin. Render thread only.
 */
public final class Projection {
    private static final Matrix4f VIEW_PROJ = new Matrix4f();
    private static final Matrix4f CULL = new Matrix4f();
    private static final FrustumIntersection FRUSTUM = new FrustumIntersection();
    private static final Vector4f TMP = new Vector4f();
    private static double camX, camY, camZ;
    private static float partialTick;
    private static boolean valid;
    private static long frame;

    private Projection() {
    }

    /** Called by the mixin once per frame before the world renders. */
    public static void capture(Matrix4fc viewRotation, Matrix4fc projection, Matrix4fc cullProjection,
                               double cx, double cy, double cz, float pt) {
        projection.mul(viewRotation, VIEW_PROJ);
        cullProjection.mul(viewRotation, CULL);
        FRUSTUM.set(CULL);
        camX = cx;
        camY = cy;
        camZ = cz;
        partialTick = pt;
        valid = true;
        frame++;
    }

    /** @return a counter incremented once per rendered world frame */
    public static long frame() { return frame; }

    public static boolean isValid() { return valid; }
    public static double camX() { return camX; }
    public static double camY() { return camY; }
    public static double camZ() { return camZ; }
    /** @return the partial tick the world was rendered with (use it to interpolate entities) */
    public static float partialTick() { return partialTick; }

    /** @return whether a world-space box intersects the view frustum */
    public static boolean visible(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return !valid || FRUSTUM.testAab((float) (minX - camX), (float) (minY - camY), (float) (minZ - camZ),
                (float) (maxX - camX), (float) (maxY - camY), (float) (maxZ - camZ));
    }

    /**
     * Projects a world point into GUI coordinates.
     *
     * @param out receives {x, y, depth (0..1, smaller is nearer)}
     * @return false if the point is behind the camera
     */
    public static boolean toScreen(double x, double y, double z, float guiWidth, float guiHeight, float[] out) {
        if (!valid) {
            return false;
        }
        TMP.set((float) (x - camX), (float) (y - camY), (float) (z - camZ), 1f);
        VIEW_PROJ.transform(TMP);
        if (TMP.w <= 0.05f) {
            return false;
        }
        float nx = TMP.x / TMP.w;
        float ny = TMP.y / TMP.w;
        out[0] = (nx * 0.5f + 0.5f) * guiWidth;
        out[1] = (1f - (ny * 0.5f + 0.5f)) * guiHeight;
        out[2] = TMP.z / TMP.w * 0.5f + 0.5f;
        return true;
    }

    /** Forgets the matrices (world unloaded). */
    public static void invalidate() {
        valid = false;
    }
}
