package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.effect.MobEffectInstance;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

import java.util.ArrayList;
import java.util.List;

/** Active effects: "Speed II  1:23" in each effect's color. */
public final class PotionsElement extends HudElement {
    private final List<String> lines = new ArrayList<>();
    private final List<Integer> colors = new ArrayList<>();
    private long lastRefresh;

    public PotionsElement() {
        super("potions", "Potion effects", HudLayout.Anchor.MIDDLE_RIGHT, -2, 0, true);
    }

    private void refresh(boolean editor) {
        long now = System.currentTimeMillis();
        if (now - lastRefresh < 200) {
            return;
        }
        lastRefresh = now;
        lines.clear();
        colors.clear();
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            float tickRate = Minecraft.getInstance().level == null ? 20 : Minecraft.getInstance().level.tickRateManager().tickrate();
            for (MobEffectInstance e : p.getActiveEffects()) {
                String name = e.getEffect().value().getDisplayName().getString();
                String level = e.getAmplifier() > 0 ? " " + roman(e.getAmplifier() + 1) : "";
                String time = e.isInfiniteDuration() ? "∞" : StringUtil.formatTickDuration(e.getDuration(), tickRate);
                lines.add(name + level + "  " + time);
                colors.add(e.getEffect().value().getColor() | 0xFF000000);
            }
        }
        if (lines.isEmpty() && editor) {
            lines.add("Speed II  1:23");
            colors.add(0xFF33EBFF);
            lines.add("Strength  0:45");
            colors.add(0xFFFFC700);
        }
    }

    private static String roman(int n) {
        return switch (n) {
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> Integer.toString(n);
        };
    }

    @Override
    public boolean isShowing() {
        return !lines.isEmpty();
    }

    @Override
    public float width() {
        float w = 30;
        for (String l : lines) {
            w = Math.max(w, font().width(l) + 4);
        }
        return w;
    }

    @Override
    public float height() {
        return Math.max(1, lines.size()) * 10;
    }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        refresh(editor);
        float w = width();
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i);
            float x = alignRight() ? w - 2 - font().width(l) : 2;
            font().draw(g, l, x, i * 10 + 1, Renderer2D.mix(colors.get(i), Theme.TEXT, 0.25f), true);
        }
    }
}
