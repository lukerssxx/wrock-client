package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.setting.ColorSetting;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.util.Easing;

/**
 * Color swatch that expands into an HSV picker: saturation/value square, hue bar, and an alpha
 * bar if the setting allows alpha. The square is two stacked gradients (white to hue
 * horizontally, transparent to black vertically).
 */
final class ColorWidget extends Widget {
    private static final float SQUARE = 46;
    private static final float BAR = 6;
    private final ColorSetting setting;
    private final Animation open = Animation.eased(0, 180, Easing.EASE_OUT_CUBIC);
    private final float[] hsv = new float[3];
    private boolean expanded;
    private int drag; // 0 none, 1 square, 2 hue, 3 alpha
    private float hue;

    ColorWidget(ColorSetting setting) {
        this.setting = setting;
        Hsv.fromArgb(setting.argb(), hsv);
        hue = hsv[0];
    }

    @Override public Setting<?> setting() { return setting; }

    private float pickerHeight() {
        return 4 + SQUARE + 4 + BAR + (setting.allowsAlpha() ? 4 + BAR : 0) + 4;
    }

    @Override
    public float height() {
        return ROW + pickerHeight() * open.getFloat();
    }

    @Override
    public void render(GuiGraphics g, float x, float y, float w, int mx, int my) {
        layout(x, y, w);
        if (drag != 0) {
            apply(mx, my);
        }
        float t = open.set(expanded ? 1 : 0).getFloat();
        if (in(mx, my, x, y, w, ROW)) {
            Renderer2D.rect(g, x, y, w, ROW, theme().hover());
        }
        label(g, setting.name());
        float sw = 18;
        Renderer2D.roundedRect(g, x + w - PAD - sw, y + 3, sw, 8, 2, setting.argb());
        Renderer2D.roundedOutline(g, x + w - PAD - sw, y + 3, sw, 8, 2, 1, 0x40FFFFFF);
        if (t <= 0.01f) {
            return;
        }
        Renderer2D.pushScissor(g, x, y + ROW, w, pickerHeight() * t);
        Hsv.fromArgb(setting.argb(), hsv);
        if (hsv[1] > 0.001f && hsv[2] > 0.001f) {
            hue = hsv[0]; // keep the last hue while the color is gray/black
        }
        float px = x + PAD;
        float pw = w - 2 * PAD;
        float py = y + ROW + 4;
        int hueColor = Hsv.toRgb(hue, 1, 1);
        Renderer2D.gradientH(g, (int) px, (int) py, (int) pw, (int) SQUARE, 0xFFFFFFFF, hueColor);
        Renderer2D.gradientV(g, (int) px, py, (int) pw, SQUARE, 0x00000000, 0xFF000000);
        Renderer2D.circle(g, px + hsv[1] * pw, py + (1 - hsv[2]) * SQUARE, 2.5f, 0xFFFFFFFF);
        Renderer2D.circle(g, px + hsv[1] * pw, py + (1 - hsv[2]) * SQUARE, 1.5f, setting.argb() | 0xFF000000);
        float hy = py + SQUARE + 4;
        float seg = pw / 6f;
        for (int i = 0; i < 6; i++) {
            Renderer2D.gradientH(g, Math.round(px + i * seg), (int) hy, Math.round(px + (i + 1) * seg) - Math.round(px + i * seg),
                    (int) BAR, Hsv.toRgb(i / 6f, 1, 1), Hsv.toRgb((i + 1) / 6f, 1, 1));
        }
        Renderer2D.rect(g, px + hue * pw - 1, hy - 1, 2, BAR + 2, 0xFFFFFFFF);
        if (setting.allowsAlpha()) {
            float ay = hy + BAR + 4;
            Renderer2D.rect(g, px, ay, pw, BAR, 0xFF3A3A3A);
            Renderer2D.gradientH(g, (int) px, (int) ay, (int) pw, (int) BAR, setting.argb() & 0x00FFFFFF, setting.argb() | 0xFF000000);
            Renderer2D.rect(g, px + setting.alpha() / 255f * pw - 1, ay - 1, 2, BAR + 2, 0xFFFFFFFF);
        }
        Renderer2D.popScissor(g);
    }

    private void apply(double mx, double my) {
        float px = x + PAD;
        float pw = w - 2 * PAD;
        float py = y + ROW + 4;
        float fx = (float) Math.max(0, Math.min(1, (mx - px) / pw));
        int alpha = setting.alpha();
        switch (drag) {
            case 1 -> {
                float fy = (float) Math.max(0, Math.min(1, (my - py) / SQUARE));
                setting.set((Hsv.toRgb(hue, fx, 1 - fy) & 0x00FFFFFF) | alpha << 24);
            }
            case 2 -> {
                hue = Math.min(0.999f, fx);
                Hsv.fromArgb(setting.argb(), hsv);
                float s = hsv[1] < 0.001f ? 1 : hsv[1];
                float v = hsv[2] < 0.001f ? 1 : hsv[2];
                setting.set((Hsv.toRgb(hue, s, v) & 0x00FFFFFF) | alpha << 24);
            }
            case 3 -> setting.set((setting.argb() & 0x00FFFFFF) | Math.round(fx * 255) << 24);
            default -> { }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, x, y, w, ROW)) {
            expanded = !expanded;
            return true;
        }
        if (!expanded || button != 0) {
            return false;
        }
        float px = x + PAD;
        float pw = w - 2 * PAD;
        float py = y + ROW + 4;
        float hy = py + SQUARE + 4;
        if (in(mx, my, px, py, pw, SQUARE)) {
            drag = 1;
        } else if (in(mx, my, px, hy - 1, pw, BAR + 2)) {
            drag = 2;
        } else if (setting.allowsAlpha() && in(mx, my, px, hy + BAR + 3, pw, BAR + 2)) {
            drag = 3;
        } else {
            return false;
        }
        apply(mx, my);
        return true;
    }

    @Override
    public void mouseDragged(double mx, double my) {
        if (drag != 0) {
            apply(mx, my);
        }
    }

    @Override
    public void mouseReleased(double mx, double my, int button) {
        drag = 0;
    }
}
