package wrock.ui.hud.elements;

import net.minecraft.client.gui.GuiGraphics;
import wrock.core.CombatTracker;
import wrock.core.WrockClient;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;
import wrock.util.Easing;

/** "x5 combo" with a short scale pop each time the combo grows. Hidden at 0 (outside the editor). */
public final class ComboElement extends HudElement {
    private int lastCombo;
    private String text = "x0";

    public ComboElement() {
        super("combo", "Combo counter", HudLayout.Anchor.CENTER, 0, -40, true);
    }

    @Override public float width() { return 60; }
    @Override public float height() { return 22; }

    @Override
    public void render(GuiGraphics g, float pt, boolean editor) {
        CombatTracker ct = WrockClient.get().combat();
        int combo = ct.combo();
        if (combo == 0 && !editor) {
            lastCombo = 0;
            return;
        }
        int shownCombo = combo == 0 ? 3 : combo;
        if (shownCombo != lastCombo) {
            lastCombo = shownCombo;
            text = "x" + shownCombo;
        }
        long age = System.currentTimeMillis() - ct.comboChangedMs();
        float pop = combo == 0 ? 0 : (float) (1 - Easing.clamped(Easing.EASE_OUT_CUBIC, age / 220.0));
        float scale = 1.6f + 0.5f * pop;
        float tw = font().width(text, true) * scale;
        g.pose().pushMatrix();
        g.pose().translate(width() / 2 - tw / 2, 11 - 4.5f * scale);
        g.pose().scale(scale, scale);
        font().draw(g, text, 0, 0, theme().accent(), true, true);
        g.pose().popMatrix();
        font().drawCentered(g, "combo", width() / 2, 16, Theme.TEXT_DIM, true);
    }
}
