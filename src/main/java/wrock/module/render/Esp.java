package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import wrock.event.Subscribe;
import wrock.event.events.WorldOverlay2DEvent;
import wrock.event.events.Render3DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Interp;
import wrock.render.Projection;
import wrock.render.Render3D;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.setting.EnumSetting;
import wrock.setting.NumberSetting;

import java.util.Set;

/**
 * Entity ESP.
 * <ul>
 *   <li><b>Box</b>: wireframe hitbox, drawn through walls (one batched line draw).</li>
 *   <li><b>Filled</b>: translucent hitbox plus edges.</li>
 *   <li><b>2D</b>: screen-space rectangle around the projected hitbox (drawn on the HUD pass with
 *   the frame's exact matrices, so it doesn't swim).</li>
 *   <li><b>Glow</b>: vanilla's entity outline shader, recolored ({@code MinecraftMixin} /
 *   {@code EntityMixin}). Follows the model silhouette and renders through walls.</li>
 * </ul>
 * Positions are interpolated with the world's partial tick.
 */
@Module.Info(name = "ESP", description = "Highlights entities through walls (box, filled, 2D or glow).", category = Category.RENDER)
public final class Esp extends Module {
    public enum Mode { BOX, FILLED, TWO_D, GLOW }

    private final EnumSetting<Mode> mode = add(new EnumSetting<>("Mode", "How entities are drawn", Mode.BOX));
    private final BoolSetting throughWalls = add(new BoolSetting("Through walls", "Ignore depth (Box/Filled)", true));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill alpha", "Opacity of the filled box", 0.18, 0.02, 0.8, 0.02));
    private final EntityTargets targets = new EntityTargets(true, Set.of(EntityTargets.PLAYERS, EntityTargets.MONSTERS));
    private final double[] box = new double[6];
    private final float[] p = new float[3];

    public Esp() {
        targets.settings().forEach(this::add);
        fillAlpha.visibleWhen(() -> mode.is(Mode.FILLED));
        throughWalls.visibleWhen(() -> mode.is(Mode.BOX) || mode.is(Mode.FILLED));
    }

    @Override
    public String suffix() { return mode.displayValue(); }

    /** @return the outline color for vanilla's glow pass, or 0 to leave the entity alone */
    public int glowColor(Entity e) {
        return isEnabled() && mode.is(Mode.GLOW) ? targets.colorFor(e) : 0;
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        if (!mode.is(Mode.BOX) && !mode.is(Mode.FILLED)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Render3D r = e.renderer();
        float pt = e.partialTick();
        boolean xray = throughWalls.isOn();
        for (Entity ent : mc.level.entitiesForRendering()) {
            int c = targets.colorFor(ent);
            if (c == 0) {
                continue;
            }
            Interp.box(ent, pt, box);
            if (!Projection.visible(box[0], box[1], box[2], box[3], box[4], box[5])) {
                continue;
            }
            if (mode.is(Mode.FILLED)) {
                r.filledBox(box[0], box[1], box[2], box[3], box[4], box[5],
                        Renderer2D.alpha(c, (int) (255 * fillAlpha.value())), xray);
            }
            r.box(box[0], box[1], box[2], box[3], box[4], box[5], c, xray);
        }
    }

    @Subscribe
    private void on2D(WorldOverlay2DEvent e) {
        if (!mode.is(Mode.TWO_D)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) {
            return;
        }
        GuiGraphics g = e.graphics();
        float w = g.guiWidth();
        float h = g.guiHeight();
        float pt = Projection.partialTick();
        for (Entity ent : mc.level.entitiesForRendering()) {
            int c = targets.colorFor(ent);
            if (c == 0) {
                continue;
            }
            Interp.box(ent, pt, box);
            if (!Projection.visible(box[0], box[1], box[2], box[3], box[4], box[5])) {
                continue;
            }
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            boolean any = false;
            for (int i = 0; i < 8; i++) {
                double x = (i & 1) == 0 ? box[0] : box[3];
                double y = (i & 2) == 0 ? box[1] : box[4];
                double z = (i & 4) == 0 ? box[2] : box[5];
                if (!Projection.toScreen(x, y, z, w, h, p)) {
                    continue;
                }
                any = true;
                minX = Math.min(minX, p[0]);
                minY = Math.min(minY, p[1]);
                maxX = Math.max(maxX, p[0]);
                maxY = Math.max(maxY, p[1]);
            }
            if (!any || maxX - minX < 1) {
                continue;
            }
            // Black backing outline plus colored outline for contrast on any background.
            Renderer2D.roundedOutline(g, minX - 1, minY - 1, maxX - minX + 2, maxY - minY + 2, 0, 3, 0xA0000000);
            Renderer2D.roundedOutline(g, minX, minY, maxX - minX, maxY - minY, 0, 1, c);
        }
    }
}
