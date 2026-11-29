package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.setting.IdListSetting;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.util.Easing;

import java.util.ArrayList;
import java.util.List;

/**
 * Block/item id list: expands to show the entries (click × to remove) and an input to add one
 * ({@code diamond_ore} or {@code minecraft:diamond_ore}). Invalid input flashes red.
 */
final class IdListWidget extends Widget {
    private static final float ENTRY = 11;
    private static final int MAX_SHOWN = 8;
    private final IdListSetting setting;
    private final TextField input = new TextField(64);
    private final Animation open = Animation.eased(0, 180, Easing.EASE_OUT_CUBIC);
    private boolean expanded;
    private long errorUntil;
    private List<String> shown = List.of();

    IdListWidget(IdListSetting setting) {
        this.setting = setting;
    }

    @Override public Setting<?> setting() { return setting; }

    private float bodyHeight() {
        int n = Math.min(MAX_SHOWN, setting.get().size());
        boolean more = setting.get().size() > MAX_SHOWN;
        return n * ENTRY + (more ? ENTRY : 0) + 16;
    }

    @Override
    public float height() {
        return ROW + bodyHeight() * open.getFloat();
    }

    @Override
    public void render(GuiGraphics g, float x, float y, float w, int mx, int my) {
        layout(x, y, w);
        float t = open.set(expanded ? 1 : 0).getFloat();
        if (in(mx, my, x, y, w, ROW)) {
            Renderer2D.rect(g, x, y, w, ROW, theme().hover());
        }
        label(g, setting.name());
        String c = setting.displayValue();
        font().draw(g, c, x + w - PAD - font().width(c), y + 3, theme().accent(), false);
        if (t <= 0.01f) {
            return;
        }
        Renderer2D.pushScissor(g, x, y + ROW, w, bodyHeight() * t);
        shown = new ArrayList<>(setting.get()).subList(0, Math.min(MAX_SHOWN, setting.get().size()));
        float ey = y + ROW;
        for (String id : shown) {
            String nice = id.startsWith("minecraft:") ? id.substring(10) : id;
            font().draw(g, font().ellipsize(nice, (int) (w - 2 * PAD - 12)), x + PAD + 2, ey + 1.5f, Theme.TEXT_DIM, false);
            boolean hx = in(mx, my, x + w - PAD - 8, ey, 8, ENTRY);
            font().draw(g, "×", x + w - PAD - 7, ey + 1.5f, hx ? Theme.ERROR : Theme.TEXT_FAINT, false);
            ey += ENTRY;
        }
        if (setting.get().size() > MAX_SHOWN) {
            font().draw(g, "+" + (setting.get().size() - MAX_SHOWN) + " more (.get to list)", x + PAD + 2, ey + 1.5f, Theme.TEXT_FAINT, false);
            ey += ENTRY;
        }
        int border = System.currentTimeMillis() < errorUntil ? Theme.ERROR : 0x30FFFFFF;
        input.render(g, x + PAD, ey + 2, w - 2 * PAD, 12, "+ add id, Enter", border);
        Renderer2D.popScissor(g);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, x, y, w, ROW)) {
            expanded = !expanded;
            input.setFocused(false);
            return true;
        }
        if (!expanded) {
            return false;
        }
        float ey = y + ROW;
        for (String id : shown) {
            if (in(mx, my, x + w - PAD - 8, ey, 8, ENTRY)) {
                setting.remove(id);
                return true;
            }
            ey += ENTRY;
        }
        input.setFocused(input.contains(mx, my));
        return input.focused();
    }

    @Override
    public boolean keyPressed(int key, int modifiers) {
        if (!input.focused()) {
            return false;
        }
        if (key == 257 || key == 335) {
            if (setting.add(input.text())) {
                input.setText("");
            } else {
                errorUntil = System.currentTimeMillis() + 600;
            }
            return true;
        }
        return input.keyPressed(key, modifiers);
    }

    @Override public boolean charTyped(String text) { return input.charTyped(text); }
    @Override public boolean wantsKeyboard() { return input.focused(); }
    @Override public void unfocus() { input.setFocused(false); }
}
