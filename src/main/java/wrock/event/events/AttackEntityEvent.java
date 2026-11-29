package wrock.event.events;

import net.minecraft.world.entity.Entity;
import wrock.event.CancellableEvent;

/** The local player is about to attack {@link #target()}. Cancel to suppress the attack. */
public final class AttackEntityEvent extends CancellableEvent {
    private final Entity target;

    public AttackEntityEvent(Entity target) {
        this.target = target;
    }

    public Entity target() { return target; }
}
