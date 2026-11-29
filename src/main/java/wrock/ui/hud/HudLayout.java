package wrock.ui.hud;

/**
 * Pure layout math for HUD elements (unit-tested).
 *
 * <p>An element stores an {@link Anchor} plus an offset in GUI pixels. Its top-left corner on
 * screen is {@code anchor * screen + offset - anchor * size}: an element anchored right grows
 * leftward, one anchored bottom grows upward, and resizing the window keeps elements glued to
 * their corner. When an element is dropped in the editor, {@link #fromScreen} picks the anchor
 * from which third of the screen its center is in.</p>
 */
public final class HudLayout {
    /** Pixels within which the editor snaps to edges and center lines. */
    public static final float SNAP = 4;
    /** Default margin from screen edges. */
    public static final float MARGIN = 2;

    /** Nine-point anchor. fx/fy are 0, 0.5 or 1. */
    public enum Anchor {
        TOP_LEFT(0, 0), TOP_CENTER(0.5f, 0), TOP_RIGHT(1, 0),
        MIDDLE_LEFT(0, 0.5f), CENTER(0.5f, 0.5f), MIDDLE_RIGHT(1, 0.5f),
        BOTTOM_LEFT(0, 1), BOTTOM_CENTER(0.5f, 1), BOTTOM_RIGHT(1, 1);

        public final float fx;
        public final float fy;

        Anchor(float fx, float fy) {
            this.fx = fx;
            this.fy = fy;
        }

        static Anchor of(int col, int row) {
            return values()[row * 3 + col];
        }
    }

    private HudLayout() {
    }

    /** @return screen X of the element's left edge */
    public static float screenX(Anchor a, float offsetX, float scaledWidth, float screenW) {
        return a.fx * screenW + offsetX - a.fx * scaledWidth;
    }

    /** @return screen Y of the element's top edge */
    public static float screenY(Anchor a, float offsetY, float scaledHeight, float screenH) {
        return a.fy * screenH + offsetY - a.fy * scaledHeight;
    }

    /**
     * Inverse of {@link #screenX}/{@link #screenY}: picks the anchor by which screen third the
     * element's center is in, then the offset that keeps it at (x, y).
     *
     * @return {anchorOrdinal, offsetX, offsetY}
     */
    public static float[] fromScreen(float x, float y, float w, float h, float screenW, float screenH) {
        float cx = x + w / 2;
        float cy = y + h / 2;
        int col = cx < screenW / 3 ? 0 : cx < 2 * screenW / 3 ? 1 : 2;
        int row = cy < screenH / 3 ? 0 : cy < 2 * screenH / 3 ? 1 : 2;
        Anchor a = Anchor.of(col, row);
        float ox = x - (a.fx * screenW - a.fx * w);
        float oy = y - (a.fy * screenH - a.fy * h);
        return new float[] {a.ordinal(), ox, oy};
    }

    /** Clamps a position so the whole element stays on screen. @return {x, y} */
    public static float[] clamp(float x, float y, float w, float h, float screenW, float screenH) {
        return new float[] {
                Math.max(0, Math.min(x, screenW - w)),
                Math.max(0, Math.min(y, screenH - h))
        };
    }

    /**
     * Snaps a dragged element to the screen edges (with {@link #MARGIN}) and to the horizontal
     * and vertical center lines when within {@link #SNAP} pixels.
     *
     * @return {x, y, snappedX (0/1), snappedY (0/1)}
     */
    public static float[] snap(float x, float y, float w, float h, float screenW, float screenH) {
        float sx = x;
        float sy = y;
        float hitX = 0;
        float hitY = 0;
        float[] xs = {MARGIN, screenW - w - MARGIN, (screenW - w) / 2};
        for (float cand : xs) {
            if (Math.abs(x - cand) <= SNAP) {
                sx = cand;
                hitX = 1;
                break;
            }
        }
        float[] ys = {MARGIN, screenH - h - MARGIN, (screenH - h) / 2};
        for (float cand : ys) {
            if (Math.abs(y - cand) <= SNAP) {
                sy = cand;
                hitY = 1;
                break;
            }
        }
        return new float[] {sx, sy, hitX, hitY};
    }

    /**
     * Where a row of height {@code h} spanning [{@code x0}, {@code x1}] can go at or below
     * {@code y} without overlapping any of the rectangles ({@code x, y, w, h} quadruples): each
     * overlap moves it to just below that rectangle, until it overlaps none.
     */
    public static float flow(float y, float h, float x0, float x1, float[] rects, int count, float gap) {
        boolean moved = true;
        for (int guard = 0; moved && guard <= count; guard++) {
            moved = false;
            for (int i = 0; i < count; i++) {
                float rx = rects[i * 4], ry = rects[i * 4 + 1], rw = rects[i * 4 + 2], rh = rects[i * 4 + 3];
                if (x1 > rx && x0 < rx + rw && y + h > ry && y < ry + rh) {
                    y = ry + rh + gap;
                    moved = true;
                }
            }
        }
        return y;
    }
}
