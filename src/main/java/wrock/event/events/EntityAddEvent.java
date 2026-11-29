package wrock.event.events;

import net.minecraft.world.entity.Entity;
import wrock.event.Event;

/** An entity was added to the client level. */
public final class EntityAddEvent extends Event {
    private final Entity entity;

    public EntityAddEvent(Entity entity) {
        this.entity = entity;
    }

    public Entity entity() { return entity; }
}
