package wrock.ui.menu;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.util.Easing;

/** A themed, animated button for Wrock's own screens. */
final class MenuButton {
    final String label;
    final Runnable action;
    final boolean primary;
    float x, y, w, h;
    private final Animation hover = Animation.eased(0, 140, Easing.EASE_OUT_QUAD);

    MenuButton(String label, boolean primary, Runnable action) {
        this.label = label;
        this.primary = primary;
        this.action = action;
    }

    MenuButton at(float x, float y, float w, float h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        return this;
    }

    boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    void render(GuiGraphics g, int mx, int my) {
        Theme th = Theme.INSTANCE;
        float t = hover.set(contains(mx, my) ? 1 : 0).getFloat();
        int base = primary ? Renderer2D.alpha(th.accent(), 0xD0) : th.surface();
        int bg = Renderer2D.mix(base, primary ? th.accent() : Renderer2D.alpha(0x2A2638, 0xF0), t);
        if (t > 0.01f) {
            Renderer2D.glow(g, x, y, w, h, th.rounding() + 1, 6 * t, Renderer2D.alpha(th.accent(), Math.round(0x60 * t)));
        }
        Renderer2D.roundedRect(g, x, y, w, h, th.rounding() + 1, bg);
        if (!primary) {
            Renderer2D.roundedOutline(g, x, y, w, h, th.rounding() + 1, 1, Renderer2D.mix(0x30FFFFFF, th.accent(), t));
        }
        th.font().drawCentered(g, label, x + w / 2 + 2 * t, y + (h - 8) / 2f, primary ? 0xFFFFFFFF : Theme.TEXT, false);
    }
}
