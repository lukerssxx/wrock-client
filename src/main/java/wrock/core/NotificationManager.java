package wrock.core;

import wrock.module.Notifier;
import wrock.util.Easing;
import wrock.util.Log;

import java.util.function.LongSupplier;

/**
 * Toast notifications (bottom-right). This class is the model: timing, stacking, dedupe and
 * animation progress. {@code wrock.module.client.Notifications} draws it. Everything is also
 * logged.
 *
 * <ul>
 *   <li>At most {@link #MAX_VISIBLE} toasts. A new one pushes out the oldest.</li>
 *   <li>Repeating the newest message (e.g. toggling the same module twice quickly) restarts
 *   that toast instead of stacking a duplicate. This prevents flicker and spam.</li>
 *   <li>Slide in over {@link #ANIM_MS} ms (ease-out cubic), hold, slide out over the last
 *   {@link #ANIM_MS} ms.</li>
 * </ul>
 * Thread-safe ({@code synchronized}); rendering reads via {@link #snapshot}, which doesn't
 * allocate.
 */
public final class NotificationManager implements Notifier {
    public static final int MAX_VISIBLE = 5;
    public static final long ANIM_MS = 200;

    /** One toast. Fields are read by the renderer. */
    public static final class Toast {
        Level level;
        String message;
        long startMs;
        /** Cached text width; -1 until the renderer measures it. */
        public int width = -1;
        /** Animated stack offset used by the renderer; NaN until first drawn. */
        public float renderY = Float.NaN;

        public Level level() { return level; }
        public String message() { return message; }
        public long startMs() { return startMs; }
    }

    private final LongSupplier clockMs;
    private final Toast[] toasts = new Toast[MAX_VISIBLE];
    private int count;
    private volatile long durationMs = 2500;
    private volatile boolean showToggles = true;
    private volatile boolean enabled = true;

    public NotificationManager() {
        this(System::currentTimeMillis);
    }

    /** Test constructor. */
    public NotificationManager(LongSupplier clockMs) {
        this.clockMs = clockMs;
    }

    /** Total time a toast stays, including animations (min 2 * {@link #ANIM_MS}). */
    public void setDurationMs(long ms) { this.durationMs = Math.max(2 * ANIM_MS, ms); }
    public long durationMs() { return durationMs; }
    public void setShowToggles(boolean show) { this.showToggles = show; }
    /** When disabled, notifications are only logged. */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            synchronized (this) {
                count = 0;
            }
        }
    }

    @Override
    public void notify(Level level, String message) {
        Log.info("[{}] {}", level, message);
        if (!enabled) {
            return;
        }
        synchronized (this) {
            long now = clockMs.getAsLong();
            prune(now);
            if (count > 0 && toasts[0].message.equals(message) && toasts[0].level == level) {
                // Restart without re-playing the slide-in (no flicker).
                toasts[0].startMs = now - ANIM_MS;
                return;
            }
            Toast t = count == MAX_VISIBLE ? toasts[MAX_VISIBLE - 1] : new Toast();
            if (count < MAX_VISIBLE) {
                count++;
            }
            System.arraycopy(toasts, 0, toasts, 1, count - 1);
            t.level = level;
            t.message = message;
            t.startMs = now;
            t.width = -1;
            t.renderY = Float.NaN;
            toasts[0] = t;
        }
    }

    @Override
    public void toggled(wrock.module.Module module, boolean enabledNow) {
        if (showToggles) {
            Notifier.super.toggled(module, enabledNow);
        } else {
            Log.info("{} {}", module.name(), enabledNow ? "enabled" : "disabled");
        }
    }

    /**
     * Copies the live toasts (newest first) into {@code out}.
     *
     * @return how many were copied
     */
    public synchronized int snapshot(Toast[] out) {
        prune(clockMs.getAsLong());
        int n = Math.min(count, out.length);
        System.arraycopy(toasts, 0, out, 0, n);
        return n;
    }

    /** @return 0..1 how far the toast is slid in (1 = fully visible) */
    public double slide(Toast t) {
        long age = clockMs.getAsLong() - t.startMs;
        long d = durationMs;
        if (age < 0) {
            return 0;
        }
        if (age < ANIM_MS) {
            return Easing.EASE_OUT_CUBIC.apply(age / (double) ANIM_MS);
        }
        if (age > d - ANIM_MS) {
            return Easing.EASE_OUT_CUBIC.apply(Math.max(0, d - age) / (double) ANIM_MS);
        }
        return 1;
    }

    /** @return 0..1 of the toast's lifetime that's left (for a progress bar) */
    public double remaining(Toast t) {
        return Math.max(0, Math.min(1, 1 - (clockMs.getAsLong() - t.startMs) / (double) durationMs));
    }

    /** @return live toast count */
    public synchronized int count() {
        prune(clockMs.getAsLong());
        return count;
    }

    private void prune(long now) {
        while (count > 0 && now - toasts[count - 1].startMs >= durationMs) {
            count--;
            toasts[count] = null;
        }
    }
}
