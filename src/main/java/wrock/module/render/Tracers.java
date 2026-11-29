package wrock.module.render;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Interp;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.setting.EnumSetting;

import java.util.Set;

/**
 * Lines from the crosshair to entities. The line starts a little in front of the camera along
 * the view direction, so it appears to come out of the crosshair, and ends at the entity's body
 * or eyes. Optionally fades with distance.
 */
@Module.Info(name = "Tracers", description = "Lines from your crosshair to entities.", category = Category.RENDER)
public final class Tracers extends Module {
    public enum Target { BODY, EYES, FEET }

    private final EnumSetting<Target> target = add(new EnumSetting<>("Target", "Where lines end", Target.BODY));
    private final BoolSetting fade = add(new BoolSetting("Distance fade", "Fainter lines for far entities", true));
    private final EntityTargets targets = new EntityTargets(false, Set.of(EntityTargets.PLAYERS));

    public Tracers() {
        targets.settings().forEach(this::add);
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 pos = cam.position();
        Vec3 look = Vec3.directionFromRotation(cam.xRot(), cam.yRot());
        double sx = pos.x + look.x * 0.6, sy = pos.y + look.y * 0.6, sz = pos.z + look.z * 0.6;
        float pt = e.partialTick();
        double range = targets.range.value();
        for (Entity ent : mc.level.entitiesForRendering()) {
            int c = targets.colorFor(ent);
            if (c == 0) {
                continue;
            }
            double x = Interp.x(ent, pt), y = Interp.y(ent, pt), z = Interp.z(ent, pt);
            y += switch (target.get()) {
                case BODY -> ent.getBbHeight() * 0.5;
                case EYES -> ent.getEyeHeight();
                case FEET -> 0;
            };
            if (fade.isOn()) {
                double d = Math.sqrt((x - pos.x) * (x - pos.x) + (y - pos.y) * (y - pos.y) + (z - pos.z) * (z - pos.z));
                c = Renderer2D.fade(c, (float) Math.max(0.25, 1 - d / range));
            }
            e.renderer().line(sx, sy, sz, x, y, z, c, true);
        }
    }
}
