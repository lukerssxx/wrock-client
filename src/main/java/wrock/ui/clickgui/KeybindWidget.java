package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Renderer2D;
import wrock.setting.KeybindSetting;
import wrock.setting.Setting;
import wrock.ui.Theme;

/** Click, then press a key. Esc cancels; Backspace/Delete unbinds. */
final class KeybindWidget extends Widget {
    private static final int ESCAPE = 256;
    private static final int BACKSPACE = 259;
    private static final int DELETE = 261;
    private final KeybindSetting setting;
    private boolean listening;

    KeybindWidget(KeybindSetting setting) {
        this.setting = setting;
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
        String text = listening ? "Press a key..." : setting.displayValue();
        float tw = font().width(text);
        float bx = x + w - PAD - tw - 6;
        Renderer2D.roundedRect(g, bx, y + 2, tw + 6, ROW - 4, 3, listening ? Renderer2D.alpha(theme().accent(), 0x60) : theme().surface());
        font().draw(g, text, bx + 3, y + 3, listening ? Theme.TEXT : (setting.isBound() ? theme().accent() : Theme.TEXT_FAINT), false);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (hovered(mx, my)) {
            listening = !listening;
            return true;
        }
        listening = false;
        return false;
    }

    @Override
    public boolean keyPressed(int key, int modifiers) {
        if (!listening) {
            return false;
        }
        if (key == BACKSPACE || key == DELETE) {
            setting.unbind();
        } else if (key != ESCAPE) {
            setting.set(key);
        }
        listening = false;
        return true;
    }

    @Override public boolean wantsKeyboard() { return listening; }
    @Override public void unfocus() { listening = false; }
}
