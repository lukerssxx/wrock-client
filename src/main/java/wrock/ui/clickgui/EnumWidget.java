package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.setting.EnumSetting;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.util.Easing;

/** Dropdown: click opens the option list below (animated), right-click cycles backwards. */
final class EnumWidget<E extends Enum<E>> extends Widget {
    private static final float OPTION = 12;
    private final EnumSetting<E> setting;
    private final E[] values;
    private final Animation open = Animation.eased(0, 160, Easing.EASE_OUT_CUBIC);
    private boolean expanded;

    EnumWidget(EnumSetting<E> setting) {
        this.setting = setting;
        this.values = setting.values();
    }

    @Override public Setting<?> setting() { return setting; }

    @Override
    public float height() {
        return ROW + values.length * OPTION * open.getFloat();
    }

    @Override
    public void render(GuiGraphics g, float x, float y, float w, int mx, int my) {
        layout(x, y, w);
        float openT = open.set(expanded ? 1 : 0).getFloat();
        if (in(mx, my, x, y, w, ROW)) {
            Renderer2D.rect(g, x, y, w, ROW, theme().hover());
        }
        label(g, setting.name());
        String v = setting.displayValue();
        String arrow = expanded ? "▴" : "▾";
        float vw = font().width(v);
        font().draw(g, v, x + w - PAD - vw - 8, y + 3, theme().accent(), false);
        font().draw(g, arrow, x + w - PAD - 5, y + 3, Theme.TEXT_DIM, false);
        if (openT <= 0.01f) {
            return;
        }
        float listH = values.length * OPTION * openT;
        Renderer2D.pushScissor(g, x, y + ROW, w, listH);
        Renderer2D.roundedRect(g, x + PAD, y + ROW, w - 2 * PAD, values.length * OPTION, 3, theme().surface());
        for (int i = 0; i < values.length; i++) {
            float oy = y + ROW + i * OPTION;
            boolean sel = values[i] == setting.get();
            if (in(mx, my, x + PAD, oy, w - 2 * PAD, OPTION) && expanded) {
                Renderer2D.rect(g, x + PAD, oy, w - 2 * PAD, OPTION, theme().hover());
            }
            if (sel) {
                Renderer2D.rect(g, x + PAD, oy + 2, 2, OPTION - 4, theme().accent());
            }
            font().draw(g, EnumSetting.pretty(values[i]), x + PAD + 6, oy + 2, sel ? Theme.TEXT : Theme.TEXT_DIM, false);
        }
        Renderer2D.popScissor(g);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, x, y, w, ROW)) {
            if (button == 1) {
                setting.cycle(false);
            } else {
                expanded = !expanded;
            }
            return true;
        }
        if (expanded) {
            for (int i = 0; i < values.length; i++) {
                if (in(mx, my, x + PAD, y + ROW + i * OPTION, w - 2 * PAD, OPTION)) {
                    setting.set(values[i]);
                    expanded = false;
                    return true;
                }
            }
        }
        return false;
    }
}
