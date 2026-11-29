package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.util.Easing;

/** Animated switch. */
final class BoolWidget extends Widget {
    private final BoolSetting setting;
    private final Animation knob;

    BoolWidget(BoolSetting setting) {
        this.setting = setting;
        this.knob = Animation.eased(setting.isOn() ? 1 : 0, 160, Easing.EASE_OUT_CUBIC);
    }

    @Override public Setting<?> setting() { return setting; }
    @Override public float height() { return ROW; }

    @Override
    public void render(GuiGraphics g, float x, float y, float w, int mx, int my) {
        layout(x, y, w);
        if (hovered(mx, my)) {
            Renderer2D.rect(g, x, y, w, height(), theme().hover());
        }
        label(g, setting.name());
        float t = knob.set(setting.isOn() ? 1 : 0).getFloat();
        float sw = 16, sh = 8;
        float sx = x + w - PAD - sw;
        float sy = y + (ROW - sh) / 2;
        Renderer2D.roundedRect(g, sx, sy, sw, sh, sh / 2, Renderer2D.mix(theme().track(), theme().accent(), t));
        Renderer2D.circle(g, sx + sh / 2 + (sw - sh) * t, sy + sh / 2, sh / 2 - 1, Theme.TEXT);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (hovered(mx, my) && button == 0) {
            setting.toggle();
            return true;
        }
        return false;
    }
}
