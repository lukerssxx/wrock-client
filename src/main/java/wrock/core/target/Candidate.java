package wrock.core.target;

/**
 * One possible target, as plain data. {@link TargetManager} keeps a pool of these and refills
 * them each query, so selection allocates nothing per tick once the pool is warm.
 */
public final class Candidate {
    /** Rough entity class for filtering. */
    public enum Kind { PLAYER, HOSTILE, PASSIVE, OTHER }

    /** The underlying entity (an {@code Entity} in game, anything in tests). */
    public Object handle;
    public Kind kind = Kind.OTHER;
    public boolean alive;
    public boolean invisible;
    public boolean friend;
    public float health;
    public int armor;
    public int hurtTime;
    /** Hitbox. */
    public double minX, minY, minZ, maxX, maxY, maxZ;

    // computed by TargetManager
    double distanceSq;
    double angle;

    /** @return hitbox center X */
    public double centerX() { return (minX + maxX) * 0.5; }
    public double centerY() { return (minY + maxY) * 0.5; }
    public double centerZ() { return (minZ + maxZ) * 0.5; }

    /** @return squared distance from the eyes to the nearest point on the hitbox (last query) */
    public double distanceSq() { return distanceSq; }

    /** @return angle in degrees between the look vector and the hitbox center (last query) */
    public double angle() { return angle; }

    /** Sets the hitbox. */
    public Candidate box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        return this;
    }
}
