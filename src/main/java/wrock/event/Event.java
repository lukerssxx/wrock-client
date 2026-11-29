package wrock.event;

/**
 * Base type for everything posted on the {@link EventBus}.
 *
 * <p>Listeners are matched on the <em>exact</em> runtime class of the posted event, so
 * {@code TickEvent.Pre} and {@code TickEvent.Post} are separate channels. Hot-path events
 * are reused instances (see each event's {@code INSTANCE} or {@code fire} helper) so posting
 * them does not allocate; they are only ever posted from the client thread.</p>
 */
public abstract class Event {
}
