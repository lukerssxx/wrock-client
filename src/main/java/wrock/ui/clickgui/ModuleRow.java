package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.module.Module;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.util.Easing;

import java.util.ArrayList;
import java.util.List;

/**
 * One module in a panel. Left-click toggles, right-click expands the settings (animated height).
 * Enabled modules get an accent bar and tint that fade in and out.
 */
final class ModuleRow {
    static final float HEIGHT = 16;

    final Module module;
    private final List<Widget> widgets = new ArrayList<>();
    private final Animation expand = Animation.eased(0, 200, Easing.EASE_OUT_CUBIC);
    private final Animation active;
    private final Animation hover = Animation.eased(0, 120, Easing.EASE_OUT_QUAD);
    private boolean expanded;
    private float x, y, w;
    int searchScore = 1;

    ModuleRow(Module module) {
        this.module = module;
        for (Setting<?> s : module.settings()) {
            widgets.add(Widget.of(s));
        }
        this.active = Animation.eased(module.isEnabled() ? 1 : 0, 180, Easing.EASE_OUT_CUBIC);
    }

    List<Widget> widgets() { return widgets; }

    private float settingsHeight() {
        float h = 0;
        for (Widget wd : widgets) {
            if (wd.setting().isVisible()) {
                h += wd.height();
            }
        }
        return h + 2;
    }

    float height() {
        return HEIGHT + settingsHeight() * expand.getFloat();
    }

    boolean headerHovered(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + HEIGHT;
    }

    void render(GuiGraphics g, float x, float y, float w, int mx, int my, boolean highlight) {
        this.x = x;
        this.y = y;
        this.w = w;
        Theme th = Theme.INSTANCE;
        float on = active.set(module.isEnabled() ? 1 : 0).getFloat();
        float hv = hover.set(headerHovered(mx, my) ? 1 : 0).getFloat();
        if (on > 0.01f) {
            Renderer2D.rect(g, x, y, w, HEIGHT, Renderer2D.alpha(th.accent(), Math.round(0x38 * on)));
            Renderer2D.rect(g, x, y + 2, 2 * on, HEIGHT - 4, th.accent());
        }
        if (hv > 0.01f) {
            Renderer2D.rect(g, x, y, w, HEIGHT, Renderer2D.fade(th.hover(), hv));
        }
        int textColor = Renderer2D.mix(Theme.TEXT_DIM, Theme.TEXT, Math.max(on, hv * 0.6f));
        if (highlight) {
            textColor = th.accent2();
        }
        th.font().draw(g, module.name(), x + 7 + 2 * on, y + 4.5f, textColor, false);
        if (widgets.size() > 1 || !module.isToggleable()) {
            float e = expand.getFloat();
            String chev = e > 0.5f ? "−" : "+";
            th.font().draw(g, chev, x + w - 10, y + 4.5f, Renderer2D.fade(Theme.TEXT_FAINT, 0.6f + 0.4f * hv), false);
        }
        float e = expand.set(expanded ? 1 : 0).getFloat();
        if (e > 0.01f) {
            float sh = settingsHeight() * e;
            Renderer2D.rect(g, x, y + HEIGHT, w, sh, 0x30000000);
            Renderer2D.pushScissor(g, x, y + HEIGHT, w, sh);
            float wy = y + HEIGHT + 1;
            for (Widget wd : widgets) {
                if (wd.setting().isVisible()) {
                    wd.render(g, x + 2, wy, w - 2, mx, my);
                    wy += wd.height();
                }
            }
            Renderer2D.popScissor(g);
        }
    }

    /** @return true if consumed */
    boolean mouseClicked(double mx, double my, int button) {
        if (headerHovered(mx, my)) {
            if (button == 0) {
                module.toggle();
            } else if (button == 1) {
                expanded = !expanded;
                if (!expanded) {
                    widgets.forEach(Widget::unfocus);
                }
            }
            return true;
        }
        if (expanded && mx >= x && mx < x + w && my >= y + HEIGHT && my < y + height()) {
            for (Widget wd : widgets) {
                if (wd.setting().isVisible() && wd.mouseClicked(mx, my, button)) {
                    return true;
                }
            }
            return true;
        }
        return false;
    }

    boolean isExpanded() { return expanded; }
}
