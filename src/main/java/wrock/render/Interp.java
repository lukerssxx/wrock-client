package wrock.render;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * Frame-interpolated entity positions. Entities move in 20 Hz ticks; drawing them at the
 * interpolated position (the same partial tick the world used, {@link Projection#partialTick()})
 * keeps overlays glued to models instead of stepping 20 times a second, which is the main
 * cause of "jittery ESP".
 */
public final class Interp {
    private Interp() {
    }

    public static double x(Entity e, float pt) { return e.xOld + (e.getX() - e.xOld) * pt; }
    public static double y(Entity e, float pt) { return e.yOld + (e.getY() - e.yOld) * pt; }
    public static double z(Entity e, float pt) { return e.zOld + (e.getZ() - e.zOld) * pt; }

    /**
     * @param out receives {minX, minY, minZ, maxX, maxY, maxZ} of the interpolated hitbox
     */
    public static double[] box(Entity e, float pt, double[] out) {
        AABB b = e.getBoundingBox();
        double dx = x(e, pt) - e.getX();
        double dy = y(e, pt) - e.getY();
        double dz = z(e, pt) - e.getZ();
        out[0] = b.minX + dx;
        out[1] = b.minY + dy;
        out[2] = b.minZ + dz;
        out[3] = b.maxX + dx;
        out[4] = b.maxY + dy;
        out[5] = b.maxZ + dz;
        return out;
    }
}
