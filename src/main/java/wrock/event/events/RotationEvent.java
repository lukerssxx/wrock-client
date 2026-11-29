package wrock.event.events;

import wrock.event.Event;

/**
 * The rotation the server will receive this tick. Only {@code RotationManager} posts this,
 * so modules can observe (not write) the final server-side yaw/pitch. Reused instance.
 */
public final class RotationEvent extends Event {
    private static final RotationEvent INSTANCE = new RotationEvent();

    private float yaw;
    private float pitch;

    private RotationEvent() {
    }

    /** Resets and returns the shared instance. */
    public static RotationEvent of(float yaw, float pitch) {
        INSTANCE.yaw = yaw;
        INSTANCE.pitch = pitch;
        return INSTANCE;
    }

    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
}
