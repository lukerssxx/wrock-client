package wrock.render;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;

/**
 * 2D drawing primitives on top of the 1.21.6+ GUI render state.
 *
 * <p>All shapes go through {@link ShapeState} on the vanilla GUI pipeline, so they layer, clip
 * (scissor) and batch exactly like vanilla widgets. Vanilla merges consecutive elements on the
 * same pipeline into one draw call. Coordinates are GUI-scaled floats, so sub-pixel animation
 * offsets don't snap.</p>
 *
 * <ul>
 *   <li>{@link #rect}, {@link #gradientV}, {@link #gradientH}: plain rectangles (vanilla fills)</li>
 *   <li>{@link #roundedRect}, {@link #roundedGradient}, {@link #roundedOutline}, {@link #circle}</li>
 *   <li>{@link #shadow} / {@link #glow}: a soft feathered edge made with a vertex-alpha
 *   gradient (no extra passes)</li>
 *   <li>{@link #pushScissor} / {@link #popScissor}: nested clipping (vanilla's scissor stack
 *   intersects nested areas)</li>
 *   <li>{@link #blurBehind}: vanilla's menu blur for everything drawn before this layer. Only
 *   one blur per frame is allowed; Screen backgrounds already use it, so screens call this
 *   instead of {@code renderBlurredBackground} when they want blur.</li>
 * </ul>
 */
public final class Renderer2D {
    private Renderer2D() {
    }

    public static void rect(GuiGraphics g, float x, float y, float w, float h, int color) {
        roundedRect(g, x, y, w, h, 0, color);
    }

    /** Vertical gradient, top to bottom. */
    public static void gradientV(GuiGraphics g, float x, float y, float w, float h, int top, int bottom) {
        submit(g, ShapeState.Kind.FILL, x, y, w, h, 0, 0, top, bottom);
    }

    /** Horizontal gradient, left to right. Integer-aligned (vanilla fillGradient rotated via pose). */
    public static void gradientH(GuiGraphics g, int x, int y, int w, int h, int left, int right) {
        g.pose().pushMatrix();
        g.pose().translate(x, y + h);
        g.pose().rotate((float) (-Math.PI / 2));
        g.fillGradient(0, 0, h, w, left, right);
        g.pose().popMatrix();
    }

    public static void roundedRect(GuiGraphics g, float x, float y, float w, float h, float radius, int color) {
        submit(g, ShapeState.Kind.FILL, x, y, w, h, radius, 0, color, color);
    }

    /** Rounded rectangle with a vertical gradient. */
    public static void roundedGradient(GuiGraphics g, float x, float y, float w, float h, float radius, int top, int bottom) {
        submit(g, ShapeState.Kind.FILL, x, y, w, h, radius, 0, top, bottom);
    }

    /** Outline drawn inside the bounds, {@code thickness} wide. */
    public static void roundedOutline(GuiGraphics g, float x, float y, float w, float h, float radius, float thickness, int color) {
        submit(g, ShapeState.Kind.OUTLINE, x, y, w, h, radius, thickness, color, color);
    }

    public static void circle(GuiGraphics g, float cx, float cy, float r, int color) {
        roundedRect(g, cx - r, cy - r, 2 * r, 2 * r, r, color);
    }

    /** Soft shadow around a rounded rect: {@code color} at the edge fading to transparent over {@code spread}. */
    public static void shadow(GuiGraphics g, float x, float y, float w, float h, float radius, float spread, int color) {
        submit(g, ShapeState.Kind.FEATHER, x, y, w, h, radius, spread, color, color & 0x00FFFFFF);
    }

    /**
     * Glow: a soft blob, i.e. the shape filled with {@code color} plus a feathered edge fading out
     * over {@code spread}. Unlike {@link #shadow} the middle is filled, because a glow is usually
     * drawn <em>behind</em> something transparent (text, a logo).
     */
    public static void glow(GuiGraphics g, float x, float y, float w, float h, float radius, float spread, int color) {
        roundedRect(g, x, y, w, h, radius, color);
        shadow(g, x, y, w, h, radius, spread, color);
    }

    /** Pushes a clip rectangle (intersected with the current one). */
    public static void pushScissor(GuiGraphics g, float x, float y, float w, float h) {
        g.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
    }

    public static void popScissor(GuiGraphics g) {
        g.disableScissor();
    }

    /** @return whether a point is inside the current clip area */
    public static boolean inScissor(GuiGraphics g, int x, int y) {
        return g.containsPointInScissor(x, y);
    }

    /** Blurs everything drawn before the current layer (vanilla menu blur; once per frame). */
    public static void blurBehind(GuiGraphics g) {
        g.blurBeforeThisStratum();
        g.nextStratum();
    }

    /** @return {@code color} with alpha multiplied by {@code factor} (0..1) */
    public static int fade(int color, float factor) {
        int a = Math.round((color >>> 24) * Math.max(0, Math.min(1, factor)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    /** @return the color with its alpha replaced */
    public static int alpha(int color, int alpha) {
        return ((alpha & 255) << 24) | (color & 0x00FFFFFF);
    }

    /** Linear ARGB blend. */
    public static int mix(int a, int b, float t) {
        return ShapeState.lerpColor(a, b, t);
    }

    private static void submit(GuiGraphics g, ShapeState.Kind kind, float x, float y, float w, float h, float radius,
                               float size, int a, int b) {
        if (w <= 0 || h <= 0 || ((a >>> 24) == 0 && (b >>> 24) == 0)) {
            return;
        }
        ScreenRectangle scissor = g.scissorStack.peek();
        g.guiRenderState.submitGuiElement(new ShapeState(kind, g.pose(), x, y, w, h, radius, size, a, b, scissor));
    }
}
