package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import wrock.core.WrockClient;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;
import wrock.util.Easing;

import java.util.Locale;

/**
 * The entity you last hit (for 6 s), or else the one under the crosshair: name, animated health
 * bar, health and distance. The bar eases toward the new value, so damage reads as a slide and
 * a switch of target doesn't flash.
 */
public final class TargetInfoElement extends HudElement {
    private static final float W = 130;
    private static final float H = 34;
    private final Animation health = Animation.eased(1, 300, Easing.EASE_OUT_CUBIC);
    private Entity lastShown;
    private String cachedName = "";
    private String cachedStats = "";
    private float cachedHp = -1;
    private int cachedDist = -1;

    public TargetInfoElement() {
        super("target", "Target info", HudLayout.Anchor.CENTER, 0, 40, true);
    }

    @Override public float width() { return W; }
    @Override public float height() { return H; }

    private LivingEntity target() {
        LivingEntity t = WrockClient.get().combat().target();
        if (t != null) {
            return t;
        }
        Entity e = Minecraft.getInstance().crosshairPickEntity;
        return e instanceof LivingEntity l && l.isAlive() ? l : null;
    }

    @Override
    public void render(GuiGraphics g, float pt, boolean editor) {
        LocalPlayer p = Minecraft.getInstance().player;
        LivingEntity t = p == null ? null : target();
        String name;
        float frac;
        String stats;
        if (t == null) {
            if (!editor) {
                lastShown = null;
                return;
            }
            name = "Training Dummy";
            frac = 0.65f;
            stats = "13.0 hp · 3.2 m";
        } else {
            if (t != lastShown) {
                lastShown = t;
                cachedName = t.getName().getString();
                health.snap(Math.min(1, t.getHealth() / t.getMaxHealth()));
                cachedHp = -1;
            }
            float hp = t.getHealth() + t.getAbsorptionAmount();
            int dist = Math.round(p.distanceTo(t) * 10);
            if (hp != cachedHp || dist != cachedDist) {
                cachedHp = hp;
                cachedDist = dist;
                cachedStats = String.format(Locale.ROOT, "%.1f hp · %.1f m", hp, dist / 10f);
            }
            name = cachedName;
            frac = (float) health.set(Math.min(1, t.getHealth() / t.getMaxHealth())).get();
            stats = cachedStats;
        }
        Theme th = theme();
        Renderer2D.shadow(g, 0, 0, W, H, th.rounding(), 5, 0x50000000);
        Renderer2D.roundedRect(g, 0, 0, W, H, th.rounding(), th.panel());
        font().draw(g, font().ellipsize(name, (int) W - 12), 6, 5, Theme.TEXT, false, true);
        font().draw(g, stats, 6, 15, Theme.TEXT_DIM, false);
        float bw = W - 12;
        Renderer2D.roundedRect(g, 6, H - 7, bw, 3, 1.5f, th.track());
        int c = Renderer2D.mix(Theme.ERROR, Theme.SUCCESS, frac);
        Renderer2D.roundedRect(g, 6, H - 7, bw * Math.max(0, Math.min(1, frac)), 3, 1.5f, c);
    }
}
