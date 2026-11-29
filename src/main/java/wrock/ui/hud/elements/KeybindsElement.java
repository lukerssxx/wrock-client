package wrock.ui.hud.elements;

import net.minecraft.client.gui.GuiGraphics;
import wrock.core.WrockClient;
import wrock.module.Module;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

/** Modules with a key bound, and whether each is on. */
public final class KeybindsElement extends HudElement {
    public KeybindsElement() {
        super("keybinds", "Keybinds", HudLayout.Anchor.MIDDLE_LEFT, 4, 30, false);
    }

    private int count() {
        int n = 0;
        for (Module m : WrockClient.get().modules().all()) {
            if (m.keybind().isBound()) {
                n++;
            }
        }
        return n;
    }

    @Override
    public float width() {
        float w = font().width("Keybinds", true) + 10;
        for (Module m : WrockClient.get().modules().all()) {
            if (m.keybind().isBound()) {
                w = Math.max(w, font().width(m.name()) + 8 + font().width(m.keybind().displayValue()) + 12);
            }
        }
        return w;
    }

    @Override
    public float height() {
        return 16 + Math.max(1, count()) * 10 + 2;
    }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        Theme th = theme();
        float w = width();
        Renderer2D.roundedRect(g, 0, 0, w, height(), th.rounding(), th.panel());
        font().draw(g, "Keybinds", 5, 4, th.accent(), false, true);
        Renderer2D.rect(g, 5, 14, w - 10, 1, Renderer2D.alpha(th.accent(), 0x80));
        float y = 18;
        boolean any = false;
        for (Module m : WrockClient.get().modules().all()) {
            if (!m.keybind().isBound()) {
                continue;
            }
            any = true;
            font().draw(g, m.name(), 5, y, m.isEnabled() ? Theme.TEXT : Theme.TEXT_FAINT, false);
            String k = m.keybind().displayValue();
            font().draw(g, k, w - 5 - font().width(k), y, m.isEnabled() ? th.accent() : Theme.TEXT_FAINT, false);
            y += 10;
        }
        if (!any) {
            font().draw(g, "No keys bound", 5, y, Theme.TEXT_FAINT, false);
        }
    }
}
