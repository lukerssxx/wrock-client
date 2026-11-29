package wrock.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * One vector shape submitted to the 1.21.6+ GUI render state (same mechanism as vanilla's
 * {@code ColoredRectangleRenderState}), drawn with the vanilla {@code RenderPipelines.GUI}
 * pipeline (POSITION_COLOR quads, translucent blend, no depth test).
 *
 * <p>Geometry comes from a rounded-rectangle perimeter: 4 corners of {@code n} segments using
 * cached sin/cos tables, walked clockwise on screen. Fills are fans from the center; outlines
 * and feathers are rings between two perimeters. Each triangle is emitted as a degenerate quad,
 * since the pipeline is in QUADS mode. Winding matches vanilla's quads (counter-clockwise on
 * screen) because the pipeline back-face culls.</p>
 *
 * <p>Vertices are transformed by the pose captured at submit time, with no per-vertex
 * allocation (vanilla's {@code addVertexWith2DPose} allocates a {@code Vector2f} each call).</p>
 */
final class ShapeState implements GuiElementRenderState {
    enum Kind { FILL, OUTLINE, FEATHER }

    private static final int MAX_SEGMENTS = 16;
    private static final float[][] COS = new float[MAX_SEGMENTS + 1][];
    private static final float[][] SIN = new float[MAX_SEGMENTS + 1][];

    static {
        for (int n = 1; n <= MAX_SEGMENTS; n++) {
            COS[n] = new float[n + 1];
            SIN[n] = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                double a = Math.PI / 2 * i / n;
                COS[n][i] = (float) Math.cos(a);
                SIN[n][i] = (float) Math.sin(a);
            }
        }
    }

    private final Kind kind;
    private final Matrix3x2f pose;
    private final float x, y, w, h, radius, size;
    private final int colorA, colorB;
    private final @Nullable ScreenRectangle scissor;
    private final @Nullable ScreenRectangle bounds;

    /**
     * @param size   outline thickness, or feather spread
     * @param colorA fill top / outline / feather inner color
     * @param colorB fill bottom / feather outer color
     */
    ShapeState(Kind kind, Matrix3x2fc pose, float x, float y, float w, float h, float radius, float size,
               int colorA, int colorB, @Nullable ScreenRectangle scissor) {
        this.kind = kind;
        this.pose = new Matrix3x2f(pose);
        this.x = x;
        this.y = y;
        this.w = Math.max(0, w);
        this.h = Math.max(0, h);
        this.radius = Math.max(0, Math.min(radius, Math.min(this.w, this.h) / 2f));
        this.size = size;
        this.colorA = colorA;
        this.colorB = colorB;
        this.scissor = scissor;
        float grow = kind == Kind.FEATHER ? size : 0;
        ScreenRectangle area = new ScreenRectangle((int) Math.floor(x - grow), (int) Math.floor(y - grow),
                (int) Math.ceil(this.w + 2 * grow) + 1, (int) Math.ceil(this.h + 2 * grow) + 1).transformMaxBounds(pose);
        this.bounds = scissor != null ? scissor.intersection(area) : area;
    }

    @Override public RenderPipeline pipeline() { return RenderPipelines.GUI; }
    @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    @Override public @Nullable ScreenRectangle scissorArea() { return scissor; }
    @Override public @Nullable ScreenRectangle bounds() { return bounds; }

    static int segments(float radius) {
        return Math.max(1, Math.min(MAX_SEGMENTS, Math.round(radius * 1.2f)));
    }

    @Override
    public void buildVertices(VertexConsumer vc) {
        switch (kind) {
            case FILL -> fill(vc);
            case OUTLINE -> ring(vc, 0, -size, colorA, colorA);
            case FEATHER -> ring(vc, size, 0, colorB, colorA);
        }
    }

    private void fill(VertexConsumer vc) {
        int n = segments(radius);
        int points = 4 * (n + 1);
        float cx = x + w / 2;
        float cy = y + h / 2;
        int cc = lerpColor(colorA, colorB, 0.5f);
        float px = perimX(0, n, radius, 0);
        float py = perimY(0, n, radius, 0);
        for (int i = 1; i <= points; i++) {
            int k = i % points;
            float qx = perimX(k, n, radius, 0);
            float qy = perimY(k, n, radius, 0);
            // (center, next, current, current): counter-clockwise on screen.
            vertex(vc, cx, cy, cc);
            vertex(vc, qx, qy, gradient(qy));
            vertex(vc, px, py, gradient(py));
            vertex(vc, px, py, gradient(py));
            px = qx;
            py = qy;
        }
    }

    /**
     * Ring between the perimeter grown by {@code outer} and grown by {@code inner} (negative =
     * inset).
     */
    private void ring(VertexConsumer vc, float outer, float inner, int outerColor, int innerColor) {
        float ro = Math.max(0, radius + outer);
        float ri = Math.max(0, radius + inner);
        int n = segments(Math.max(ro, ri));
        int points = 4 * (n + 1);
        for (int i = 0; i < points; i++) {
            int k = (i + 1) % points;
            float oix = perimX(i, n, ro, outer), oiy = perimY(i, n, ro, outer);
            float okx = perimX(k, n, ro, outer), oky = perimY(k, n, ro, outer);
            float iix = perimX(i, n, ri, inner), iiy = perimY(i, n, ri, inner);
            float ikx = perimX(k, n, ri, inner), iky = perimY(k, n, ri, inner);
            vertex(vc, oix, oiy, outerColor);
            vertex(vc, iix, iiy, innerColor);
            vertex(vc, ikx, iky, innerColor);
            vertex(vc, okx, oky, outerColor);
        }
    }

    /**
     * Perimeter point {@code i} of the rectangle grown by {@code grow} with corner radius
     * {@code r}. Corners in clockwise order: top-left, top-right, bottom-right, bottom-left.
     */
    private float perimX(int i, int n, float r, float grow) {
        int corner = i / (n + 1);
        int s = i % (n + 1);
        float left = x - grow, right = x + w + grow;
        return switch (corner) {
            case 0 -> left + r - r * COS[n][s];        // 180..270 deg
            case 1 -> right - r + r * SIN[n][s];       // 270..360
            case 2 -> right - r + r * COS[n][s];       // 0..90
            default -> left + r - r * SIN[n][s];       // 90..180
        };
    }

    private float perimY(int i, int n, float r, float grow) {
        int corner = i / (n + 1);
        int s = i % (n + 1);
        float top = y - grow, bottom = y + h + grow;
        return switch (corner) {
            case 0 -> top + r - r * SIN[n][s];
            case 1 -> top + r - r * COS[n][s];
            case 2 -> bottom - r + r * SIN[n][s];
            default -> bottom - r + r * COS[n][s];
        };
    }

    // ---- test hooks (package-private) ----

    /** @return number of perimeter points for this shape's radius */
    int perimeterPoints() {
        return 4 * (segments(radius) + 1);
    }

    /** @return perimeter point {@code i} (grow 0) */
    float pointX(int i) { return perimX(i, segments(radius), radius, 0); }
    float pointY(int i) { return perimY(i, segments(radius), radius, 0); }

    private int gradient(float py) {
        if (colorA == colorB || h <= 0) {
            return colorA;
        }
        return lerpColor(colorA, colorB, (py - y) / h);
    }

    private void vertex(VertexConsumer vc, float vx, float vy, int color) {
        float tx = pose.m00() * vx + pose.m10() * vy + pose.m20();
        float ty = pose.m01() * vx + pose.m11() * vy + pose.m21();
        vc.addVertex(tx, ty, 0).setColor(color);
    }

    static int lerpColor(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16
                | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }
}
