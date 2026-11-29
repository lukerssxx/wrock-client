package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.setting.Setting;
import wrock.setting.StringSetting;

/** Text setting: label, then a text box. The value commits on every keystroke. */
final class StringWidget extends Widget {
    private final StringSetting setting;
    private final TextField field;

    StringWidget(StringSetting setting) {
        this.setting = setting;
        this.field = new TextField(setting.maxLength());
    }

    @Override public Setting<?> setting() { return setting; }
    @Override public float height() { return ROW + 15; }

    @Override
    public void render(GuiGraphics g, float x, float y, float w, int mx, int my) {
        layout(x, y, w);
        if (!field.focused()) {
            field.setText(setting.get());
        }
        label(g, setting.name());
        field.render(g, x + PAD, y + ROW, w - 2 * PAD, 12, "", 0x30FFFFFF);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        field.setFocused(field.contains(mx, my));
        return field.focused();
    }

    @Override
    public boolean keyPressed(int key, int modifiers) {
        boolean used = field.keyPressed(key, modifiers);
        setting.set(field.text());
        return used;
    }

    @Override
    public boolean charTyped(String text) {
        boolean used = field.charTyped(text);
        setting.set(field.text());
        return used;
    }

    @Override public boolean wantsKeyboard() { return field.focused(); }
    @Override public void unfocus() { field.setFocused(false); }
}
