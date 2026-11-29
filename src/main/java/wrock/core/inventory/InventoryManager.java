package wrock.core.inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * A queue for inventory clicks, so modules that move items never interleave
 * clicks and leave a stack on the cursor.
 *
 * <ul>
 *   <li>A <b>task</b> is an ordered click list run atomically in one tick.</li>
 *   <li>Each owner has at most one pending task; submitting again replaces it.</li>
 *   <li>At most one task runs per tick, the highest priority first (FIFO within a priority),
 *   then the queue waits {@code delayTicks} so actions look human and the server keeps up.</li>
 *   <li>Tasks only run when {@link Executor#canAct()} says so (in game, no foreign container
 *   open). Otherwise they wait until they expire.</li>
 * </ul>
 * Plain Java; {@code MinecraftInventoryExecutor} does the real clicks.
 */
public final class InventoryManager {

    /** Performs clicks. */
    public interface Executor {
        /** @return whether clicking the player inventory is possible right now */
        boolean canAct();

        void click(InventoryClick click);
    }

    private static final class Task {
        final Object owner;
        final int priority;
        final List<InventoryClick> clicks;
        final long sequence;
        final long expiresAt;

        Task(Object owner, int priority, List<InventoryClick> clicks, long sequence, long expiresAt) {
            this.owner = owner;
            this.priority = priority;
            this.clicks = clicks;
            this.sequence = sequence;
            this.expiresAt = expiresAt;
        }
    }

    /** Ticks a task may wait for its turn before it's dropped as stale. */
    public static final int DEFAULT_TTL_TICKS = 20;

    private final Executor executor;
    private final List<Task> queue = new ArrayList<>();
    private int delayTicks = 1;
    private int cooldown;
    private long tick;
    private long sequence;

    public InventoryManager(Executor executor) {
        this.executor = executor;
    }

    /** Ticks to wait after a task before the next one may run (0 = back to back on consecutive ticks). */
    public void setDelayTicks(int ticks) { this.delayTicks = Math.max(0, ticks); }

    /**
     * Queues (or replaces) {@code owner}'s task.
     *
     * @return false if {@code clicks} is empty
     */
    public boolean submit(Object owner, int priority, List<InventoryClick> clicks) {
        if (clicks.isEmpty()) {
            return false;
        }
        cancel(owner);
        queue.add(new Task(owner, priority, List.copyOf(clicks), sequence++, tick + DEFAULT_TTL_TICKS));
        return true;
    }

    /** Removes {@code owner}'s pending task, if any. */
    public void cancel(Object owner) {
        queue.removeIf(t -> t.owner == owner);
    }

    /** @return whether {@code owner} has a pending task */
    public boolean isPending(Object owner) {
        for (Task t : queue) {
            if (t.owner == owner) {
                return true;
            }
        }
        return false;
    }

    /** @return whether any task is waiting or the cooldown is running */
    public boolean isBusy() { return !queue.isEmpty() || cooldown > 0; }

    /** @return pending task count */
    public int pending() { return queue.size(); }

    /** Drops everything (world change, panic). */
    public void clear() {
        queue.clear();
        cooldown = 0;
    }

    /**
     * Runs once per client tick.
     *
     * @return the owner whose task ran this tick, or null
     */
    public Object tick() {
        tick++;
        queue.removeIf(t -> t.expiresAt < tick);
        if (cooldown > 0) {
            cooldown--;
            return null;
        }
        if (queue.isEmpty() || !executor.canAct()) {
            return null;
        }
        Task best = null;
        for (Task t : queue) {
            if (best == null || t.priority > best.priority || (t.priority == best.priority && t.sequence < best.sequence)) {
                best = t;
            }
        }
        queue.remove(best);
        for (InventoryClick c : best.clicks) {
            executor.click(c);
        }
        cooldown = delayTicks;
        return best.owner;
    }
}
