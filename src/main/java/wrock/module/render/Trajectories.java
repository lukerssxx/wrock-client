package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Renderer2D;
import wrock.setting.ColorSetting;
import wrock.util.TrajectorySim;

import java.util.Optional;

/**
 * Predicted flight path of what you're holding: bow (by draw strength), charged crossbow,
 * trident, snowball, egg, ender pearl, splash/lingering potion, experience bottle. Physics match
 * 1.21.11's projectile tick order ({@link TrajectorySim}). Each step is raycast against blocks
 * and entity hitboxes; the impact gets a marker (and the hit entity's box is highlighted).
 */
@Module.Info(name = "Trajectories", description = "Shows where projectiles will land.", category = Category.RENDER, cheat = false)
public final class Trajectories extends Module {
    private final ColorSetting color = add(new ColorSetting("Color", "", 0xFF22D3EE, true));
    private final ColorSetting hitColor = add(new ColorSetting("Hit color", "Entity that would be hit", 0xFFF87171, true));
    private final TrajectorySim.Path path = new TrajectorySim.Path(300);
    private Entity hitEntity;

    /** Speed, gravity, pitch offset and tick order for a held item, or null if it doesn't shoot. */
    private record Params(double speed, double gravity, float pitchOffset, boolean arrow) {
    }

    private static Params params(LocalPlayer p, ItemStack stack) {
        if (stack.is(Items.BOW)) {
            float power = p.isUsingItem() && p.getUseItem() == stack ? BowItem.getPowerForTime(p.getTicksUsingItem()) : 1f;
            return power < 0.1f ? null : new Params(power * 3.0, 0.05, 0, true);
        }
        if (stack.is(Items.CROSSBOW)) {
            return CrossbowItem.isCharged(stack) ? new Params(3.15, 0.05, 0, true) : null;
        }
        if (stack.is(Items.TRIDENT)) {
            return new Params(2.5, 0.05, 0, true);
        }
        if (stack.is(Items.SNOWBALL) || stack.is(Items.EGG) || stack.is(Items.ENDER_PEARL)) {
            return new Params(1.5, 0.03, 0, false);
        }
        if (stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
            return new Params(0.5, 0.05, -20, false);
        }
        if (stack.is(Items.EXPERIENCE_BOTTLE)) {
            return new Params(0.7, 0.07, -20, false);
        }
        return null;
    }

    /** Where the drawn line starts in first person, relative to the eye (blocks). */
    private static final double HAND_SIDE = 0.32, HAND_DROP = 0.22, BLEND_BLOCKS = 8;

    @Subscribe
    private void on3D(Render3DEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        Params prm = params(p, p.getMainHandItem());
        if (prm == null) {
            prm = params(p, p.getOffhandItem());
        }
        if (prm == null) {
            return;
        }
        float pt = e.partialTick();
        float yaw = p.getViewYRot(pt), pitch = p.getViewXRot(pt);
        double[] v = TrajectorySim.velocity(yaw, pitch, prm.pitchOffset(), prm.speed());
        Vec3 motion = p.getDeltaMovement();
        double vx = v[0] + motion.x, vy = v[1] + (p.onGround() ? 0 : motion.y), vz = v[2] + motion.z;
        double sx = p.xOld + (p.getX() - p.xOld) * pt;
        double sy = p.yOld + (p.getY() - p.yOld) * pt + p.getEyeHeight() - 0.1;
        double sz = p.zOld + (p.getZ() - p.zOld) * pt;
        hitEntity = null;
        TrajectorySim.simulate(sx, sy, sz, vx, vy, vz, prm.gravity(), 0.99, prm.arrow(), mc.level.getMinY() - 8,
                (x1, y1, z1, x2, y2, z2) -> hit(p, x1, y1, z1, x2, y2, z2), path);
        int c = color.argb();
        double[] pts = path.points;
        // In first person the path leaves along the line of sight and would collapse to a dot,
        // so the drawn line starts at the hand and blends onto the exact path over the first
        // blocks. The simulation (and the landing marker) is never offset.
        double ox = 0, oy = 0, oz = 0;
        if (mc.options.getCameraType().isFirstPerson()) {
            double side = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            double yr = Math.toRadians(yaw);
            ox = -Math.cos(yr) * HAND_SIDE * side;
            oz = -Math.sin(yr) * HAND_SIDE * side;
            oy = -HAND_DROP;
        }
        double walked = 0;
        double prevX = 0, prevY = 0, prevZ = 0;
        for (int i = 0; i < path.count; i++) {
            double x = pts[i * 3], y = pts[i * 3 + 1], z = pts[i * 3 + 2];
            if (i > 0) {
                walked += Math.sqrt((x - pts[i * 3 - 3]) * (x - pts[i * 3 - 3]) + (y - pts[i * 3 - 2]) * (y - pts[i * 3 - 2])
                        + (z - pts[i * 3 - 1]) * (z - pts[i * 3 - 1]));
            }
            double k = Math.max(0, 1 - walked / BLEND_BLOCKS);
            double dx = x + ox * k, dy = y + oy * k, dz = z + oz * k;
            if (i > 0) {
                e.renderer().line(prevX, prevY, prevZ, dx, dy, dz, Renderer2D.fade(c, 0.9f), false);
            }
            prevX = dx;
            prevY = dy;
            prevZ = dz;
        }
        if (path.hit && path.count > 0) {
            int last = (path.count - 1) * 3;
            double x = pts[last], y = pts[last + 1], z = pts[last + 2];
            e.renderer().box(x - 0.15, y - 0.15, z - 0.15, x + 0.15, y + 0.15, z + 0.15, c, true);
            if (hitEntity != null) {
                AABB b = hitEntity.getBoundingBox();
                e.renderer().filledBox(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, Renderer2D.alpha(hitColor.argb(), 60), true);
                e.renderer().box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, hitColor.argb(), true);
            }
        }
    }

    /** Raycast one step against blocks and entity hitboxes; returns the nearest hit fraction. */
    private double hit(LocalPlayer p, double x1, double y1, double z1, double x2, double y2, double z2) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 a = new Vec3(x1, y1, z1), b = new Vec3(x2, y2, z2);
        BlockHitResult block = mc.level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double best = block.getType() == HitResult.Type.MISS ? -1 : a.distanceTo(block.getLocation()) / Math.max(1e-9, a.distanceTo(b));
        double len = a.distanceTo(b);
        AABB sweep = new AABB(a, b).inflate(1.0);
        for (Entity en : mc.level.getEntities(p, sweep, ent -> ent.isPickable() && !ent.isSpectator())) {
            Optional<Vec3> h = en.getBoundingBox().inflate(0.3).clip(a, b);
            if (h.isPresent()) {
                double f = a.distanceTo(h.get()) / Math.max(1e-9, len);
                if (best < 0 || f < best) {
                    best = f;
                    hitEntity = en;
                }
            }
        }
        return best;
    }
}
