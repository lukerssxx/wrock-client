package wrock.util;

/**
 * Pure projectile simulation matching 1.21.11's tick order (verified in source):
 * <ul>
 *   <li>Arrows/tridents ({@code AbstractArrow.tick}): move, then drag (0.99 in air), then gravity (0.05).</li>
 *   <li>Throwables ({@code ThrowableProjectile.tick}): gravity, then drag (0.99), then move.
 *   Snowball/egg/pearl gravity 0.03, potions 0.05, experience bottles 0.07.</li>
 * </ul>
 * Water drag isn't modeled (the path in water is short and erratic anyway).
 */
public final class TrajectorySim {
    /** Collision test for one movement segment. */
    @FunctionalInterface
    public interface HitTest {
        /** @return fraction 0..1 along the segment where it hits something, or -1 for no hit */
        double test(double x1, double y1, double z1, double x2, double y2, double z2);
    }

    /** Simulation output. {@code points} holds x,y,z triples, the last being the impact or end point. */
    public static final class Path {
        public final double[] points;
        public int count;
        public boolean hit;

        public Path(int maxPoints) {
            this.points = new double[maxPoints * 3];
        }
    }

    private TrajectorySim() {
    }

    /**
     * @param arrowOrder true for arrow tick order (move first), false for throwables
     * @return {@code out}, filled
     */
    public static Path simulate(double x, double y, double z, double vx, double vy, double vz, double gravity, double drag,
                                boolean arrowOrder, double minY, HitTest hits, Path out) {
        int max = out.points.length / 3;
        out.count = 0;
        out.hit = false;
        add(out, x, y, z);
        for (int i = 1; i < max; i++) {
            if (!arrowOrder) {
                vy -= gravity;
                vx *= drag;
                vy *= drag;
                vz *= drag;
            }
            double nx = x + vx, ny = y + vy, nz = z + vz;
            double f = hits.test(x, y, z, nx, ny, nz);
            if (f >= 0) {
                add(out, x + (nx - x) * f, y + (ny - y) * f, z + (nz - z) * f);
                out.hit = true;
                return out;
            }
            x = nx;
            y = ny;
            z = nz;
            add(out, x, y, z);
            if (y < minY) {
                return out;
            }
            if (arrowOrder) {
                vx *= drag;
                vy *= drag;
                vz *= drag;
                vy -= gravity;
            }
        }
        return out;
    }

    private static void add(Path p, double x, double y, double z) {
        int i = p.count * 3;
        p.points[i] = x;
        p.points[i + 1] = y;
        p.points[i + 2] = z;
        p.count++;
    }

    /**
     * Initial velocity as {@code Projectile.shootFromRotation} computes it (no inaccuracy).
     *
     * @param pitchOffset extra pitch (potions and experience bottles use -20)
     * @return {vx, vy, vz}
     */
    public static double[] velocity(float yaw, float pitch, float pitchOffset, double speed) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch), po = Math.toRadians(pitch + pitchOffset);
        double vx = -Math.sin(y) * Math.cos(p);
        double vy = -Math.sin(po);
        double vz = Math.cos(y) * Math.cos(p);
        double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        return new double[] {vx / len * speed, vy / len * speed, vz / len * speed};
    }
}
