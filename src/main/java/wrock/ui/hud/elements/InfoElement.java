package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import wrock.core.WrockClient;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

import java.util.Locale;

/** FPS, ping and estimated server TPS, one per line. */
public final class InfoElement extends HudElement {
    private final BoolSetting fps = add(new BoolSetting("FPS", "", true));
    private final BoolSetting ping = add(new BoolSetting("Ping", "", true));
    private final BoolSetting tps = add(new BoolSetting("TPS", "Estimated from server time updates", true));
    private final BoolSetting background = add(new BoolSetting("Background", "", true));
    private final String[] labels = new String[3];
    private final String[] values = new String[3];
    private int lines;
    private long lastUpdate;

    public InfoElement() {
        super("info", "FPS / Ping / TPS", HudLayout.Anchor.TOP_LEFT, 4, 35, true);
    }

    /** Refreshes the strings at most 4x per second (no per-frame formatting). */
    private void refresh() {
        long now = System.currentTimeMillis();
        if (now - lastUpdate < 250 && lines > 0) {
            return;
        }
        lastUpdate = now;
        Minecraft mc = Minecraft.getInstance();
        lines = 0;
        if (fps.isOn()) {
            labels[lines] = "FPS";
            values[lines++] = Integer.toString(mc.getFps());
        }
        if (ping.isOn()) {
            int ms = 0;
            if (mc.getConnection() != null && mc.player != null) {
                PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                ms = info == null ? 0 : info.getLatency();
            }
            labels[lines] = "Ping";
            values[lines++] = ms + "ms";
        }
        if (tps.isOn()) {
            labels[lines] = "TPS";
            values[lines++] = String.format(Locale.ROOT, "%.1f", WrockClient.get().tps().tps());
        }
    }

    @Override
    public float width() {
        refresh();
        float w = 40;
        for (int i = 0; i < lines; i++) {
            w = Math.max(w, font().width(labels[i]) + 6 + font().width(values[i]) + 10);
        }
        return w;
    }

    @Override
    public float height() {
        refresh();
        return Math.max(1, lines) * 10 + 4;
    }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        refresh();
        if (background.isOn()) {
            Renderer2D.roundedRect(g, 0, 0, width(), height(), theme().rounding(), theme().panel());
        }
        for (int i = 0; i < lines; i++) {
            float y = 3 + i * 10;
            font().draw(g, labels[i], 5, y, theme().accent(), !background.isOn());
            font().draw(g, values[i], 5 + font().width(labels[i]) + 6, y, Theme.TEXT, !background.isOn());
        }
    }
}
