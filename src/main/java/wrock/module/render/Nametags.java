package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import wrock.event.Subscribe;
import wrock.event.events.WorldOverlay2DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Interp;
import wrock.render.Projection;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.setting.NumberSetting;
import wrock.ui.Theme;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * Readable nametags: name, health and distance in a themed pill above each entity, optionally
 * with held item and armor. Drawn in the HUD pass by projecting the head point with the
 * frame's exact matrices ({@link Projection}), so the text is crisp at any distance and doesn't
 * swim. Far tags draw first so near ones stay on top. Vanilla nameplates are hidden for
 * targeted entities while this is on ({@code EntityRendererNameMixin}).
 */
@Module.Info(name = "Nametags", description = "Readable nametags with health, distance and gear.", category = Category.RENDER)
public final class Nametags extends Module {
    private static final int MAX = 128;
    private final BoolSetting health = add(new BoolSetting("Health", "", true));
    private final BoolSetting distance = add(new BoolSetting("Distance", "", true));
    private final BoolSetting items = add(new BoolSetting("Items", "Held item and armor above the tag", true));
    private final NumberSetting scale = add(new NumberSetting("Scale", "", 1.0, 0.5, 2.0, 0.05));
    private final EntityTargets targets = new EntityTargets(false, Set.of(EntityTargets.PLAYERS));
    private final Entity[] buf = new Entity[MAX];
    private final float[] sx = new float[MAX], sy = new float[MAX], depth = new float[MAX];
    private final Integer[] order = new Integer[MAX];
    private final float[] p = new float[3];

    public Nametags() {
        targets.settings().forEach(this::add);
        for (int i = 0; i < MAX; i++) {
            order[i] = i;
        }
    }

    /** @return whether vanilla's nameplate should be hidden for {@code e} */
    public boolean replaces(Entity e) {
        return isEnabled() && targets.colorFor(e) != 0;
    }

    @Subscribe
    private void on2D(WorldOverlay2DEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) {
            return;
        }
        GuiGraphics g = e.graphics();
        float w = g.guiWidth(), h = g.guiHeight();
        float pt = Projection.partialTick();
        int n = 0;
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (n == MAX || targets.colorFor(ent) == 0) {
                continue;
            }
            double x = Interp.x(ent, pt), y = Interp.y(ent, pt) + ent.getBbHeight() + 0.45, z = Interp.z(ent, pt);
            if (!Projection.toScreen(x, y, z, w, h, p)) {
                continue;
            }
            buf[n] = ent;
            sx[n] = p[0];
            sy[n] = p[1];
            depth[n] = p[2];
            n++;
        }
        Arrays.sort(order, 0, n, (a, b) -> Float.compare(depth[b], depth[a]));
        for (int k = 0; k < n; k++) {
            int i = order[k];
            draw(g, buf[i], sx[i], sy[i]);
            buf[i] = null;
            order[k] = k; // restore identity for next frame
        }
        for (int k = 0; k < MAX; k++) {
            order[k] = k;
        }
    }

    private void draw(GuiGraphics g, Entity ent, float x, float y) {
        Minecraft mc = Minecraft.getInstance();
        Theme th = Theme.INSTANCE;
        double dist = mc.player == null ? 0 : mc.player.distanceTo(ent);
        float s = (float) (scale.value() * Math.max(0.55, Math.min(1.0, 8.0 / Math.max(1, dist) + 0.5)));
        String name = ent.getName().getString();
        String hp = "";
        int hpColor = Theme.SUCCESS;
        if (health.isOn() && ent instanceof LivingEntity l) {
            float frac = l.getHealth() / l.getMaxHealth();
            hp = String.format(Locale.ROOT, " %.0f", l.getHealth() + l.getAbsorptionAmount());
            hpColor = Renderer2D.mix(Theme.ERROR, Theme.SUCCESS, frac);
        }
        String d = distance.isOn() ? String.format(Locale.ROOT, " %.0fm", dist) : "";
        float tw = th.font().width(name) + th.font().width(hp) + th.font().width(d);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        float bw = tw + 8;
        Renderer2D.roundedRect(g, -bw / 2, -12, bw, 12, 3, 0xB0101014);
        Renderer2D.rect(g, -bw / 2 + 2, -1.5f, bw - 4, 1, Renderer2D.alpha(targets.colorFor(ent), 0xD0));
        float cx = -tw / 2;
        th.font().draw(g, name, cx, -10, Theme.TEXT, false);
        cx += th.font().width(name);
        if (!hp.isEmpty()) {
            th.font().draw(g, hp, cx, -10, hpColor, false);
            cx += th.font().width(hp);
        }
        if (!d.isEmpty()) {
            th.font().draw(g, d, cx, -10, Theme.TEXT_DIM, false);
        }
        if (items.isOn() && ent instanceof LivingEntity l) {
            drawItems(g, l);
        }
        g.pose().popMatrix();
    }

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND};

    private void drawItems(GuiGraphics g, LivingEntity l) {
        int count = 0;
        for (EquipmentSlot slot : SLOTS) {
            if (!l.getItemBySlot(slot).isEmpty()) {
                count++;
            }
        }
        if (count == 0) {
            return;
        }
        float x = -count * 9f;
        for (EquipmentSlot slot : SLOTS) {
            ItemStack st = l.getItemBySlot(slot);
            if (st.isEmpty()) {
                continue;
            }
            g.renderItem(st, (int) x, -30);
            x += 18;
        }
    }
}
