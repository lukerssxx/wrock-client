package wrock.event.events;

import net.minecraft.network.chat.Component;
import wrock.event.CancellableEvent;

/** Chat traffic. {@link Send} is what the player typed (mutable), {@link Receive} is incoming. */
public abstract class ChatEvent extends CancellableEvent {
    /** Outgoing chat message, before commands are parsed. Cancel to keep it off the server. */
    public static final class Send extends ChatEvent {
        private String message;

        public Send(String message) { this.message = message; }
        public String message() { return message; }
        public void setMessage(String message) { this.message = message; }
    }

    /** Incoming chat or system message. Cancel to hide it. */
    public static final class Receive extends ChatEvent {
        private final Component message;

        public Receive(Component message) { this.message = message; }
        public Component message() { return message; }
    }
}
