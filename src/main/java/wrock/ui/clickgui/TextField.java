package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Renderer2D;
import wrock.ui.Theme;

/**
 * Minimal single-line text input drawn with Wrock's renderer (used by settings, the search bar
 * and the id-list editor). Caret at the end; Backspace deletes, Ctrl+Backspace deletes a word.
 */
final class TextField {
    private static final int BACKSPACE = 259;
    private static final int ENTER = 257;
    private static final int KP_ENTER = 335;
    private static final int ESCAPE = 256;
    private static final int CTRL = 2;

    private final int maxLength;
    private StringBuilder text = new StringBuilder();
    private boolean focused;
    private float x, y, w, h;
    private final long born = System.currentTimeMillis();

    TextField(int maxLength) {
        this.maxLength = maxLength;
    }

    String text() { return text.toString(); }

    void setText(String s) {
        text = new StringBuilder(s.length() > maxLength ? s.substring(0, maxLength) : s);
    }

    boolean focused() { return focused; }
    void setFocused(boolean f) { focused = f; }

    void render(GuiGraphics g, float x, float y, float w, float h, String placeholder, int borderColor) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        Theme th = Theme.INSTANCE;
        Renderer2D.roundedRect(g, x, y, w, h, 3, th.surface());
        Renderer2D.roundedOutline(g, x, y, w, h, 3, 1, focused ? th.accent() : borderColor);
        String shown = text.toString();
        float maxW = w - 8;
        while (!shown.isEmpty() && th.font().width(shown) > maxW) {
            shown = shown.substring(1); // keep the end (where the caret is) visible
        }
        float ty = y + (h - 8) / 2f;
        if (shown.isEmpty()) {
            // Leave room for the caret so it doesn't sit on the first placeholder letter.
            th.font().draw(g, placeholder, x + (focused ? 7 : 4), ty, Theme.TEXT_FAINT, false);
        } else {
            th.font().draw(g, shown, x + 4, ty, Theme.TEXT, false);
        }
        if (focused && ((System.currentTimeMillis() - born) / 500) % 2 == 0) {
            float cx = x + 4 + th.font().width(shown) + 0.5f;
            Renderer2D.rect(g, cx, ty - 1, 1, 9, Theme.TEXT);
        }
    }

    boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** @return true if consumed. Enter/Escape unfocus; the caller checks {@link #focused()} after. */
    boolean keyPressed(int key, int mods) {
        if (!focused) {
            return false;
        }
        if (key == BACKSPACE && !text.isEmpty()) {
            if ((mods & CTRL) != 0) {
                int i = text.length() - 1;
                while (i > 0 && text.charAt(i - 1) != ' ') {
                    i--;
                }
                text.setLength(Math.max(0, i));
            } else {
                text.setLength(text.length() - 1);
            }
            return true;
        }
        if (key == ENTER || key == KP_ENTER || key == ESCAPE) {
            focused = false;
            return true;
        }
        return key == BACKSPACE;
    }

    boolean charTyped(String s) {
        if (!focused) {
            return false;
        }
        for (int i = 0; i < s.length() && text.length() < maxLength; i++) {
            char c = s.charAt(i);
            if (c >= 0x20 && c != 0x7F) {
                text.append(c);
            }
        }
        return true;
    }
}
