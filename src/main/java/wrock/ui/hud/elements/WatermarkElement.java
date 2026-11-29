package wrock.ui.hud.elements;

import net.minecraft.client.gui.GuiGraphics;
import wrock.core.SafetyGate;
import wrock.core.WrockClient;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

/** "Wrock 1.0" pill, plus the safety gate status (unlocked/locked). */
public final class WatermarkElement extends HudElement {
    private final BoolSetting status = add(new BoolSetting("Safety status", "Show whether cheats are unlocked here", true));
    private final BoolSetting background = add(new BoolSetting("Background", "Rounded backing", true));

    public WatermarkElement() {
        super("watermark", "Watermark", HudLayout.Anchor.TOP_LEFT, 4, 4, true);
    }

    private static final java.util.EnumMap<SafetyGate.Status, String> STATUS_TEXT = new java.util.EnumMap<>(SafetyGate.Status.class);

    static {
        for (SafetyGate.Status s : SafetyGate.Status.values()) {
            STATUS_TEXT.put(s, (s.allowed() ? "Unlocked · " : "Locked · ") + s.label());
        }
    }

    private String statusText() {
        return STATUS_TEXT.get(WrockClient.get().gate().status());
    }

    @Override
    public float width() {
        float w = font().width("Wrock", true) + 4 + font().width(WrockClient.VERSION) + 12;
        if (status.isOn()) {
            w = Math.max(w, font().width(statusText()) + 12);
        }
        return w;
    }

    @Override
    public float height() {
        return status.isOn() ? 27 : 15;
    }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        Theme th = theme();
        float w = width();
        if (background.isOn()) {
            Renderer2D.roundedRect(g, 0, 0, w, height(), th.rounding(), th.panel());
            Renderer2D.roundedGradient(g, 0, 0, 2, height(), 1, th.accent(), th.accent2());
        }
        font().draw(g, "Wrock", 7, 4, th.accent(), !background.isOn(), true);
        font().draw(g, WrockClient.VERSION, 7 + font().width("Wrock", true) + 4, 4, Theme.TEXT_DIM, !background.isOn());
        if (status.isOn()) {
            SafetyGate.Status s = WrockClient.get().gate().status();
            int c = s.allowed() ? Theme.SUCCESS : s == SafetyGate.Status.NOT_IN_WORLD ? Theme.TEXT_DIM : Theme.ERROR;
            font().draw(g, statusText(), 7, 15, c, !background.isOn());
        }
    }
}
