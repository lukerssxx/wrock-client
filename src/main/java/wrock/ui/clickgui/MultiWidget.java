package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.setting.MultiSetting;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.util.Easing;

/** Checkbox list that expands under the label. */
final class MultiWidget extends Widget {
    private static final float OPTION = 12;
    private final MultiSetting setting;
    private final Animation open = Animation.eased(0, 160, Easing.EASE_OUT_CUBIC);
    private boolean expanded;

    MultiWidget(MultiSetting setting) {
        this.setting = setting;
    }

    @Override public Setting<?> setting() { return setting; }

    @Override
    public float height() {
        return ROW + setting.options().size() * OPTION * open.getFloat();
    }

    @Override
    public void render(GuiGraphics g, float x, float y, float w, int mx, int my) {
        layout(x, y, w);
        float t = open.set(expanded ? 1 : 0).getFloat();
        if (in(mx, my, x, y, w, ROW)) {
            Renderer2D.rect(g, x, y, w, ROW, theme().hover());
        }
        label(g, setting.name());
        String count = setting.get().size() + "/" + setting.options().size();
        font().draw(g, count, x + w - PAD - font().width(count), y + 3, theme().accent(), false);
        if (t <= 0.01f) {
            return;
        }
        Renderer2D.pushScissor(g, x, y + ROW, w, setting.options().size() * OPTION * t);
        for (int i = 0; i < setting.options().size(); i++) {
            String opt = setting.options().get(i);
            float oy = y + ROW + i * OPTION;
            boolean on = setting.isSelected(opt);
            float bx = x + PAD + 2;
            Renderer2D.roundedRect(g, bx, oy + 2, 8, 8, 2, on ? theme().accent() : theme().track());
            if (on) {
                font().draw(g, "✓", bx + 1.5f, oy + 1.5f, Theme.TEXT, false);
            }
            font().draw(g, opt, bx + 12, oy + 2, on ? Theme.TEXT : Theme.TEXT_DIM, false);
        }
        Renderer2D.popScissor(g);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, x, y, w, ROW)) {
            expanded = !expanded;
            return true;
        }
        if (expanded) {
            for (int i = 0; i < setting.options().size(); i++) {
                if (in(mx, my, x, y + ROW + i * OPTION, w, OPTION)) {
                    setting.toggle(setting.options().get(i));
                    return true;
                }
            }
        }
        return false;
    }
}
