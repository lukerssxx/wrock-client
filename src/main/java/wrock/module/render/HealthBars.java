package wrock.module.render;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import wrock.event.Subscribe;
import wrock.event.events.TickEvent;
import wrock.setting.BoolSetting;
import wrock.event.events.WorldOverlay2DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Interp;
import wrock.render.Projection;
import wrock.render.Renderer2D;
import wrock.ui.Theme;

import java.util.Set;

/**
 * A vertical health bar beside each living entity, sized to its projected hitbox (like 2D ESP),
 * red to green by health, with absorption shown in gold on top.
 */
@Module.Info(name = "HealthBars", description = "Health bars beside entities.", category = Category.RENDER)
public final class HealthBars extends Module {
    private final EntityTargets targets = new EntityTargets(false, Set.of(EntityTargets.PLAYERS, EntityTargets.MONSTERS));
    private final BoolSetting throughWalls = add(new BoolSetting("Through walls",
            "Also show entities you can't see (cave mobs under you)", false));
    private final double[] box = new double[6];
    private final float[] p = new float[3];
    /** Entity ids in range and in line of sight, refreshed each tick (raycasts stay off the render path). */
    private final IntOpenHashSet shown = new IntOpenHashSet();

    public HealthBars() {
        targets.settings().forEach(this::add);
    }

    @Subscribe
    private void onTick(TickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        shown.clear();
        if (mc.level == null || mc.player == null) {
            return;
        }
        boolean walls = throughWalls.isOn();
        for (Entity ent : mc.level.entitiesForRendering()) {
            // colorFor applies the type filter and the shared "Range" setting.
            if (ent instanceof LivingEntity && targets.colorFor(ent) != 0
                    && (walls || ent == mc.player || mc.player.hasLineOfSight(ent))) {
                shown.add(ent.getId());
            }
        }
    }

    @Subscribe
    private void on2D(WorldOverlay2DEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) {
            return;
        }
        GuiGraphics g = e.graphics();
        float w = g.guiWidth(), h = g.guiHeight(), pt = Projection.partialTick();
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof LivingEntity l) || !shown.contains(ent.getId())) {
                continue;
            }
            Interp.box(ent, pt, box);
            if (!Projection.visible(box[0], box[1], box[2], box[3], box[4], box[5])) {
                continue;
            }
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            boolean any = false;
            for (int i = 0; i < 8; i++) {
                if (Projection.toScreen((i & 1) == 0 ? box[0] : box[3], (i & 2) == 0 ? box[1] : box[4],
                        (i & 4) == 0 ? box[2] : box[5], w, h, p)) {
                    any = true;
                    minX = Math.min(minX, p[0]);
                    minY = Math.min(minY, p[1]);
                    maxY = Math.max(maxY, p[1]);
                }
            }
            if (!any || maxY - minY < 4) {
                continue;
            }
            float bh = maxY - minY;
            float frac = Math.max(0, Math.min(1, l.getHealth() / l.getMaxHealth()));
            float abs = Math.min(1, l.getAbsorptionAmount() / l.getMaxHealth());
            float x = minX - 5;
            Renderer2D.rect(g, x - 1, minY - 1, 3, bh + 2, 0xC0000000);
            Renderer2D.rect(g, x, maxY - bh * frac, 1.5f, bh * frac, Renderer2D.mix(Theme.ERROR, Theme.SUCCESS, frac));
            if (abs > 0) {
                Renderer2D.rect(g, x, maxY - bh * abs, 1.5f, bh * abs, 0xFFFFC94D);
            }
        }
    }
}
