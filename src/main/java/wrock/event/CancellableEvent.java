package wrock.event;

/**
 * An event a listener can cancel. Once cancelled, listeners further down the priority order
 * are skipped unless they subscribe with {@link Subscribe#receiveCancelled()}. Whatever fired
 * the event (usually a mixin) decides what cancellation means, e.g. dropping a packet.
 */
public abstract class CancellableEvent extends Event {
    private boolean cancelled;

    /** Cancels this event. */
    public void cancel() {
        this.cancelled = true;
    }

    /** @param cancelled the new cancellation state */
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    /** @return whether a listener cancelled this event */
    public boolean isCancelled() {
        return cancelled;
    }

    /** Clears the cancelled flag so a reused instance can be posted again. */
    protected void resetCancelled() {
        this.cancelled = false;
    }
}
