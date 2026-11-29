package wrock.event.events;

import wrock.event.Event;

/**
 * Client tick. {@link Pre} fires at the start of {@code Minecraft.tick()} (before the level and
 * player tick), {@link Post} at the end. Fired from Fabric's {@code ClientTickEvents}.
 * Both are singletons, so posting never allocates.
 */
public abstract class TickEvent extends Event {
    /** Start of the client tick. */
    public static final class Pre extends TickEvent {
        public static final Pre INSTANCE = new Pre();
        private Pre() {
        }
    }

    /** End of the client tick. */
    public static final class Post extends TickEvent {
        public static final Post INSTANCE = new Post();
        private Post() {
        }
    }
}
