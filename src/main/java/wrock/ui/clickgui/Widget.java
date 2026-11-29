package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.FontRenderer;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.EnumSetting;
import wrock.setting.IdListSetting;
import wrock.setting.KeybindSetting;
import wrock.setting.MultiSetting;
import wrock.setting.NumberSetting;
import wrock.setting.Setting;
import wrock.setting.StringSetting;
import wrock.ui.Theme;

/**
 * Editor for one {@link Setting}. Used by the ClickGUI and the HUD editor's settings panel.
 *
 * <p>Immediate-mode layout: {@link #render} records where the widget was drawn, and input
 * handlers hit-test against that. Every widget reads its value from the setting each frame, so
 * a change from a command or profile load shows up immediately.</p>
 */
public abstract class Widget {
    /** Horizontal padding inside a row. */
    protected static final float PAD = 6;
    protected static final float ROW = 14;

    protected float x;
    protected float y;
    protected float w;

    /** @return the setting being edited */
    public abstract Setting<?> setting();

    /** @return the current height (may animate) */
    public abstract float height();

    /** Draws at (x, y) with width w. Implementations must call {@link #layout} first. */
    public abstract void render(GuiGraphics g, float x, float y, float w, int mouseX, int mouseY);

    public boolean mouseClicked(double mx, double my, int button) { return false; }

    public void mouseReleased(double mx, double my, int button) { }

    public void mouseDragged(double mx, double my) { }

    public boolean mouseScrolled(double mx, double my, double amount) { return false; }

    public boolean keyPressed(int key, int modifiers) { return false; }

    public boolean charTyped(String text) { return false; }

    /** @return whether this widget is capturing the keyboard (text field focused, key capture) */
    public boolean wantsKeyboard() { return false; }

    /** Drops keyboard focus. */
    public void unfocus() { }

    protected final void layout(float x, float y, float w) {
        this.x = x;
        this.y = y;
        this.w = w;
    }

    protected final boolean hovered(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + height();
    }

    protected final boolean in(double mx, double my, float rx, float ry, float rw, float rh) {
        return mx >= rx && mx < rx + rw && my >= ry && my < ry + rh;
    }

    protected static Theme theme() { return Theme.INSTANCE; }

    protected static FontRenderer font() { return Theme.INSTANCE.font(); }

    /** Draws the setting name on the left of the first row. */
    protected final void label(GuiGraphics g, String text) {
        font().draw(g, text, x + PAD, y + 3, Theme.TEXT_DIM, false);
    }

    /** @return the widget for a setting type */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Widget of(Setting<?> s) {
        if (s instanceof BoolSetting b) return new BoolWidget(b);
        if (s instanceof NumberSetting n) return new NumberWidget(n);
        if (s instanceof EnumSetting e) return new EnumWidget(e);
        if (s instanceof MultiSetting m) return new MultiWidget(m);
        if (s instanceof ColorSetting c) return new ColorWidget(c);
        if (s instanceof KeybindSetting k) return new KeybindWidget(k);
        if (s instanceof StringSetting t) return new StringWidget(t);
        if (s instanceof IdListSetting l) return new IdListWidget(l);
        throw new IllegalArgumentException("No widget for " + s.getClass().getName());
    }
}
