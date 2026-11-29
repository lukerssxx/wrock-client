package wrock.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Lightweight section profiler for module hooks.
 *
 * <p>{@code push(name)} / {@code pop()} time a section. Calls are summed into a window, and
 * every {@link #WINDOW_NANOS} the window becomes the published stats: the average time per
 * call and the slowest single call in that window. A section is flagged when its average is
 * over {@link #BUDGET_MS}.</p>
 *
 * <p>Single-threaded by design (the client and render thread are the same thread in
 * Minecraft). Calls from any other thread (netty packet handlers) are ignored, so they can't
 * corrupt the section stack. Push/pop on a known section doesn't allocate. Unbalanced pops are ignored, not
 * thrown, so a profiler mistake can't crash the game.</p>
 */
public final class Profiler {
    /** Per-call average above which a section is flagged (spec: 1.0 ms). */
    public static final double BUDGET_MS = 1.0;
    /** Stats window length. */
    public static final long WINDOW_NANOS = 1_000_000_000L;
    private static final int MAX_DEPTH = 32;

    /** Published stats for one section. */
    public static final class Section {
        private final String name;
        private long windowCalls;
        private long windowNanos;
        private long windowMax;
        private volatile double avgMs;
        private volatile double maxMs;
        private volatile long calls;
        private volatile boolean topLevel;

        Section(String name) {
            this.name = name;
        }

        public String name() { return name; }
        /** @return mean ms per call in the last full window */
        public double avgMs() { return avgMs; }
        /** @return slowest call in the last full window, ms */
        public double maxMs() { return maxMs; }
        /** @return calls in the last full window */
        public long calls() { return calls; }
        /** @return whether this section has run outside any other section (so totals don't double count) */
        public boolean topLevel() { return topLevel; }
        /** @return whether {@link #avgMs()} is over budget */
        public boolean overBudget() { return avgMs > BUDGET_MS; }

        void roll() {
            calls = windowCalls;
            avgMs = windowCalls == 0 ? 0 : (windowNanos / (double) windowCalls) / 1e6;
            maxMs = windowMax / 1e6;
            windowCalls = 0;
            windowNanos = 0;
            windowMax = 0;
        }
    }

    private final LongSupplier clock;
    private final Map<String, Section> sections = new HashMap<>();
    private final Section[] stack = new Section[MAX_DEPTH];
    private final long[] starts = new long[MAX_DEPTH];
    private int depth;
    private long windowStart;
    private volatile boolean enabled = true;
    private final Thread owner = Thread.currentThread();

    public Profiler() {
        this(System::nanoTime);
    }

    /** Test constructor with an injectable clock. */
    public Profiler(LongSupplier clock) {
        this.clock = clock;
        this.windowStart = clock.getAsLong();
    }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isEnabled() { return enabled; }

    /** Starts timing {@code name}. Must be matched by {@link #pop()}. */
    public void push(String name) {
        if (!enabled || Thread.currentThread() != owner) {
            return;
        }
        if (depth >= MAX_DEPTH) {
            depth++;
            return;
        }
        Section s = sections.get(name);
        if (s == null) {
            s = new Section(name);
            sections.put(name, s);
        }
        if (depth == 0) {
            s.topLevel = true;
        }
        stack[depth] = s;
        starts[depth] = clock.getAsLong();
        depth++;
    }

    /** Stops timing the innermost section. */
    public void pop() {
        if (!enabled || depth == 0 || Thread.currentThread() != owner) {
            return;
        }
        depth--;
        if (depth >= MAX_DEPTH) {
            return;
        }
        long now = clock.getAsLong();
        Section s = stack[depth];
        stack[depth] = null;
        long dt = now - starts[depth];
        s.windowCalls++;
        s.windowNanos += dt;
        if (dt > s.windowMax) {
            s.windowMax = dt;
        }
        if (depth == 0 && now - windowStart >= WINDOW_NANOS) {
            windowStart = now;
            for (Section sec : sections.values()) {
                sec.roll();
            }
        }
    }

    /** @return a stats snapshot, slowest average first. Allocates; for debug UIs only. */
    public List<Section> snapshot() {
        List<Section> list = new ArrayList<>(sections.values());
        list.sort((a, b) -> Double.compare(b.avgMs(), a.avgMs()));
        return Collections.unmodifiableList(list);
    }

    /**
     * @return total ms per second across top-level sections in the last window (nested
     *         sections are already inside their parent's time)
     */
    public double totalMsPerSecond() {
        double total = 0;
        for (Section s : sections.values()) {
            if (s.topLevel) {
                total += s.avgMs() * s.calls();
            }
        }
        return total;
    }

    /** @return the section's stats, or null if it never ran */
    public Section section(String name) {
        return sections.get(name);
    }
}
