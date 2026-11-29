package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Interp;
import wrock.render.Projection;
import wrock.render.Render3D;
import wrock.setting.BoolSetting;

import java.util.Set;

/**
 * Stick-figure skeletons for players, through walls.
 *
 * <p>Bones are reconstructed from the entity's interpolated body yaw, head rotation and walk
 * cycle using the same formulas and joint positions as vanilla's {@code HumanoidModel} (arms swing
 * {@code cos(walk * 0.6662) * speed}, legs {@code * 1.4}; shoulders 22/16, hips 12/16 blocks).
 * It's an approximation: attack swings, riding and crawling poses aren't modeled. Scales with
 * the hitbox, so baby/scaled players fit too.</p>
 */
@Module.Info(name = "Skeleton", description = "Player skeletons through walls.", category = Category.RENDER)
public final class Skeleton extends Module {
    private final BoolSetting throughWalls = add(new BoolSetting("Through walls", "", true));
    private final EntityTargets targets = new EntityTargets(false, Set.of(EntityTargets.PLAYERS));

    public Skeleton() {
        targets.settings().forEach(this::add);
        targets.types.visibleWhen(() -> false); // humanoid players only
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float pt = e.partialTick();
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof Player pl)) {
                continue;
            }
            int c = targets.colorFor(ent);
            if (c == 0) {
                continue;
            }
            double x = Interp.x(pl, pt), y = Interp.y(pl, pt), z = Interp.z(pl, pt);
            if (!Projection.visible(x - 1, y, z - 1, x + 1, y + 2.2, z + 1)) {
                continue;
            }
            draw(e.renderer(), pl, x, y, z, pt, c, throughWalls.isOn());
        }
    }

    private static void draw(Render3D r, Player pl, double x, double y, double z, float pt, int c, boolean xray) {
        double s = pl.getBbHeight() / 1.8;
        if (pl.isCrouching()) {
            s *= 0.92;
        }
        double bodyYaw = Math.toRadians(pl.yBodyRotO + (pl.yBodyRot - pl.yBodyRotO) * pt);
        // Forward and right vectors for the body (Minecraft yaw: 0 = +Z).
        double fx = -Math.sin(bodyYaw), fz = Math.cos(bodyYaw);
        double rx = -fz, rz = fx;
        float walkPos = pl.walkAnimation.position(pt);
        float walkSpeed = Math.min(1f, pl.walkAnimation.speed(pt));
        double armSwing = Math.cos(walkPos * 0.6662) * walkSpeed;
        double legSwing = Math.cos(walkPos * 0.6662) * 1.4 * walkSpeed;

        double hipY = y + 0.75 * s, shoulderY = y + 1.375 * s, neckY = y + 1.5 * s;
        // Spine and shoulders/hips.
        r.line(x, hipY, z, x, neckY, z, c, xray);
        r.line(x + rx * 0.3125 * s, shoulderY, z + rz * 0.3125 * s, x - rx * 0.3125 * s, shoulderY, z - rz * 0.3125 * s, c, xray);
        r.line(x + rx * 0.12 * s, hipY, z + rz * 0.12 * s, x - rx * 0.12 * s, hipY, z - rz * 0.12 * s, c, xray);
        // Head: from neck along the look direction tilt.
        double headYaw = Math.toRadians(pl.yHeadRotO + (pl.yHeadRot - pl.yHeadRotO) * pt);
        double pitch = Math.toRadians(pl.getViewXRot(pt));
        double hx = -Math.sin(headYaw) * Math.sin(pitch) * 0.25, hz = Math.cos(headYaw) * Math.sin(pitch) * 0.25;
        r.line(x, neckY, z, x + hx * s, neckY + 0.45 * s * Math.cos(pitch), z + hz * s, c, xray);
        // Arms (right swings opposite to left), hanging 0.625 blocks.
        limb(r, x + rx * 0.3125 * s, shoulderY, z + rz * 0.3125 * s, fx, fz, -armSwing, 0.625 * s, c, xray);
        limb(r, x - rx * 0.3125 * s, shoulderY, z - rz * 0.3125 * s, fx, fz, armSwing, 0.625 * s, c, xray);
        // Legs, 0.75 blocks.
        limb(r, x + rx * 0.12 * s, hipY, z + rz * 0.12 * s, fx, fz, legSwing, 0.75 * s, c, xray);
        limb(r, x - rx * 0.12 * s, hipY, z - rz * 0.12 * s, fx, fz, -legSwing, 0.75 * s, c, xray);
    }

    /** A limb hanging down from a joint, swung forward/back by {@code angle} radians. */
    private static void limb(Render3D r, double jx, double jy, double jz, double fx, double fz, double angle, double len,
                             int c, boolean xray) {
        double down = Math.cos(angle) * len;
        double fwd = Math.sin(angle) * len;
        r.line(jx, jy, jz, jx + fx * fwd, jy - down, jz + fz * fwd, c, xray);
    }
}
