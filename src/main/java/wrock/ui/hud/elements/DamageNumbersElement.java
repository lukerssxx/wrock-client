package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import wrock.render.Projection;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Floating damage numbers. Each tick, nearby living entities' health is compared with the last
 * tick. A drop spawns a number at the entity's head that rises and fades over 1.2 s (healing
 * shows green). Positions are projected with the frame's matrices, so numbers stay attached in
 * 3D. The element's own box only matters in the editor; numbers draw where the entities are.
 */
public final class DamageNumbersElement extends HudElement {
    private static final int MAX = 64;
    private static final long LIFE_MS = 1200;
    private final Map<Integer, Float> lastHealth = new HashMap<>();
    private final double[] wx = new double[MAX], wy = new double[MAX], wz = new double[MAX];
    private final String[] text = new String[MAX];
    private final int[] color = new int[MAX];
    private final long[] born = new long[MAX];
    private int next;
    private final float[] p = new float[3];

    public DamageNumbersElement() {
        super("damage", "Damage numbers", HudLayout.Anchor.CENTER, 0, 70, true);
    }

    @Override public float width() { return 60; }
    @Override public float height() { return 14; }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer pl = mc.player;
        if (pl == null || mc.level == null) {
            lastHealth.clear();
            return;
        }
        Map<Integer, Float> seen = new HashMap<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity l) || e == pl || e.distanceToSqr(pl) > 48 * 48) {
                continue;
            }
            float hp = l.getHealth() + l.getAbsorptionAmount();
            Float before = lastHealth.get(e.getId());
            if (before != null && Math.abs(before - hp) >= 0.5f) {
                float diff = before - hp;
                spawn(e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(),
                        String.format(Locale.ROOT, diff > 0 ? "-%.1f" : "+%.1f", Math.abs(diff)),
                        diff > 0 ? Theme.ERROR : Theme.SUCCESS);
            }
            seen.put(e.getId(), hp);
        }
        lastHealth.clear();
        lastHealth.putAll(seen);
    }

    private void spawn(double x, double y, double z, String s, int c) {
        int i = next;
        next = (next + 1) % MAX;
        wx[i] = x + (Math.random() - 0.5) * 0.4;
        wy[i] = y;
        wz[i] = z + (Math.random() - 0.5) * 0.4;
        text[i] = s;
        color[i] = c;
        born[i] = System.currentTimeMillis();
    }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        if (editor) {
            font().drawCentered(g, "-4.5", width() / 2, 3, Theme.ERROR, true);
        }
    }

    /** Draws the live numbers in screen space (HUD pass, outside the element box). */
    @Override
    public void renderOverlay(GuiGraphics g) {
        long now = System.currentTimeMillis();
        for (int i = 0; i < MAX; i++) {
            if (text[i] == null) {
                continue;
            }
            long age = now - born[i];
            if (age > LIFE_MS) {
                text[i] = null;
                continue;
            }
            float t = age / (float) LIFE_MS;
            if (!Projection.toScreen(wx[i], wy[i] + t * 0.8, wz[i], g.guiWidth(), g.guiHeight(), p)) {
                continue;
            }
            float a = t < 0.7f ? 1f : 1f - (t - 0.7f) / 0.3f;
            g.pose().pushMatrix();
            g.pose().translate(p[0], p[1]);
            float s = 1.2f - 0.3f * t;
            g.pose().scale(s, s);
            font().drawCentered(g, text[i], 0, -4, Renderer2D.fade(color[i], a), true);
            g.pose().popMatrix();
        }
    }
}
