package wrock.event.events;

import wrock.event.Event;

/**
 * Around the local player's movement-packet send ({@code LocalPlayer.sendPosition}).
 * {@link Pre} is the last point to change what the server will see this tick.
 */
public abstract class PlayerUpdateEvent extends Event {
    /** Before movement packets are built. */
    public static final class Pre extends PlayerUpdateEvent {
        public static final Pre INSTANCE = new Pre();
        private Pre() {
        }
    }

    /** After movement packets were sent. */
    public static final class Post extends PlayerUpdateEvent {
        public static final Post INSTANCE = new Post();
        private Post() {
        }
    }
}
