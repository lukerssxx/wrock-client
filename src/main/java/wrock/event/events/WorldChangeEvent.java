package wrock.event.events;

import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;
import wrock.event.Event;

/**
 * The client level is about to change: a new world or dimension ({@code Minecraft.setLevel}) or
 * a disconnect ({@code Minecraft.disconnect}, with a null level). Listeners drop per-world caches
 * and cancel stale async jobs here.
 */
public final class WorldChangeEvent extends Event {
    private final @Nullable ClientLevel level;

    public WorldChangeEvent(@Nullable ClientLevel level) {
        this.level = level;
    }

    /** @return the incoming level, or null when leaving the world */
    public @Nullable ClientLevel level() {
        return level;
    }
}
