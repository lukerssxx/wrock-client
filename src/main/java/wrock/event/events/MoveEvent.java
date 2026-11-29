package wrock.event.events;

import net.minecraft.world.entity.MoverType;
import wrock.event.CancellableEvent;

/**
 * The local player is about to move by ({@link #x()}, {@link #y()}, {@link #z()}). Listeners
 * may change the motion in place. Cancelling skips the move for this tick. Reused instance,
 * kept as primitives so there is no Vec3 per tick.
 */
public final class MoveEvent extends CancellableEvent {
    private static final MoveEvent INSTANCE = new MoveEvent();

    private MoverType type;
    private double x;
    private double y;
    private double z;

    private MoveEvent() {
    }

    /** Resets and returns the shared instance. */
    public static MoveEvent of(MoverType type, double x, double y, double z) {
        INSTANCE.resetCancelled();
        INSTANCE.type = type;
        INSTANCE.x = x;
        INSTANCE.y = y;
        INSTANCE.z = z;
        return INSTANCE;
    }

    public MoverType type() { return type; }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public void setX(double x) { this.x = x; }
    public void setY(double y) { this.y = y; }
    public void setZ(double z) { this.z = z; }
}
