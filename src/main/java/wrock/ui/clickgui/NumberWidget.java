package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.setting.NumberSetting;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.util.Easing;

/** Slider: drag to set, mouse wheel to step, value shown on the right. */
final class NumberWidget extends Widget {
    private final NumberSetting setting;
    private final Animation fill;
    private boolean dragging;

    NumberWidget(NumberSetting setting) {
        this.setting = setting;
        this.fill = Animation.eased(setting.fraction(), 90, Easing.EASE_OUT_QUAD);
    }

    @Override public Setting<?> setting() { return setting; }
    @Override public float height() { return 19; }

    @Override
    public void render(GuiGraphics g, float x, float y, float w, int mx, int my) {
        layout(x, y, w);
        if (dragging) {
            update(mx);
        }
        if (hovered(mx, my) || dragging) {
            Renderer2D.rect(g, x, y, w, height(), theme().hover());
        }
        label(g, setting.name());
        String v = setting.displayValue();
        font().draw(g, v, x + w - PAD - font().width(v), y + 3, Theme.TEXT, false);
        float tx = x + PAD;
        float tw = w - 2 * PAD;
        float ty = y + 14;
        float f = dragging ? (float) setting.fraction() : fill.set(setting.fraction()).getFloat();
        if (dragging) {
            fill.snap(setting.fraction());
        }
        Renderer2D.roundedRect(g, tx, ty, tw, 2, 1, theme().track());
        Renderer2D.roundedRect(g, tx, ty, tw * f, 2, 1, theme().accent());
        Renderer2D.circle(g, tx + tw * f, ty + 1, dragging ? 3.2f : 2.6f, Theme.TEXT);
    }

    private void update(double mx) {
        float tx = x + PAD;
        float tw = w - 2 * PAD;
        setting.setFraction((mx - tx) / tw);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (hovered(mx, my) && button == 0) {
            dragging = true;
            update(mx);
            return true;
        }
        return false;
    }

    @Override
    public void mouseDragged(double mx, double my) {
        if (dragging) {
            update(mx);
        }
    }

    @Override
    public void mouseReleased(double mx, double my, int button) {
        dragging = false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        if (!hovered(mx, my)) {
            return false;
        }
        setting.set(setting.value() + Math.signum(amount) * setting.step());
        return true;
    }
}
