package wrock.ui.clickgui;

/** HSV &lt;-&gt; ARGB conversion (no java.awt dependency). */
public final class Hsv {
    private Hsv() {
    }

    /** @return {h, s, v} each 0..1 */
    public static float[] fromArgb(int argb, float[] out) {
        float r = ((argb >> 16) & 255) / 255f;
        float g = ((argb >> 8) & 255) / 255f;
        float b = (argb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        float h;
        if (d == 0) {
            h = 0;
        } else if (max == r) {
            h = ((g - b) / d) % 6;
        } else if (max == g) {
            h = (b - r) / d + 2;
        } else {
            h = (r - g) / d + 4;
        }
        h /= 6;
        if (h < 0) {
            h += 1;
        }
        out[0] = h;
        out[1] = max == 0 ? 0 : d / max;
        out[2] = max;
        return out;
    }

    /** @return opaque RGB (alpha 255) for h, s, v in 0..1 */
    public static int toRgb(float h, float s, float v) {
        float hh = (h - (float) Math.floor(h)) * 6;
        int i = (int) Math.floor(hh) % 6;
        float f = hh - (float) Math.floor(hh);
        float p = v * (1 - s);
        float q = v * (1 - f * s);
        float t = v * (1 - (1 - f) * s);
        float r, g, b;
        switch (i) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return 0xFF000000 | Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }
}
