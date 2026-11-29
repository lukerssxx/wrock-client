package wrock.event.events;

import net.minecraft.world.entity.Entity;
import wrock.event.Event;

/** An entity was removed from the client level. */
public final class EntityRemoveEvent extends Event {
    private final Entity entity;

    public EntityRemoveEvent(Entity entity) {
        this.entity = entity;
    }

    public Entity entity() { return entity; }
}
