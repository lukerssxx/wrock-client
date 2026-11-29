package wrock.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProfilerTest {
    long now;

    @Test
    void averagesAndMaxPerWindow() {
        Profiler p = new Profiler(() -> now);
        // Two calls: 0.5 ms and 2.5 ms
        p.push("a"); now += 500_000; p.pop();
        p.push("a"); now += 2_500_000; p.pop();
        now += Profiler.WINDOW_NANOS; // close the window on next pop
        p.push("b"); p.pop();
        Profiler.Section a = p.section("a");
        assertEquals(1.5, a.avgMs(), 1e-9);
        assertEquals(2.5, a.maxMs(), 1e-9);
        assertEquals(2, a.calls());
        assertTrue(a.overBudget());
    }

    @Test
    void nestingAndUnbalancedPops() {
        Profiler p = new Profiler(() -> now);
        p.pop(); // ignored
        p.push("outer");
        now += 100;
        p.push("inner");
        now += 100;
        p.pop();
        p.pop();
        now += Profiler.WINDOW_NANOS;
        p.push("x"); p.pop();
        assertEquals(0.0002, p.section("outer").avgMs(), 1e-12);
        assertEquals(0.0001, p.section("inner").avgMs(), 1e-12);
    }

    @Test
    void deepNestingDoesNotThrow() {
        Profiler p = new Profiler(() -> now);
        for (int i = 0; i < 100; i++) p.push("s" + i);
        for (int i = 0; i < 100; i++) p.pop();
        p.push("after"); p.pop();
        assertNotNull(p.section("after"));
    }

    @Test
    void ignoresCallsFromOtherThreads() throws Exception {
        Profiler p = new Profiler(() -> now);
        Thread t = new Thread(() -> {
            p.push("netty");
            now += 5_000_000;
            p.pop();
        });
        t.start();
        t.join();
        p.push("main"); now += 1; p.pop();
        assertNull(p.section("netty"), "off-thread sections are not recorded");
        assertNotNull(p.section("main"));
    }

    @Test
    void totalCountsOnlyTopLevelSections() {
        Profiler p = new Profiler(() -> now);
        p.push("outer");
        p.push("inner"); now += 2_000_000; p.pop();
        now += 1_000_000;
        p.pop();
        now += Profiler.WINDOW_NANOS;
        p.push("x"); p.pop();
        assertTrue(p.section("outer").topLevel());
        assertFalse(p.section("inner").topLevel());
        assertEquals(3.0, p.totalMsPerSecond(), 1e-9, "inner's 2 ms is already inside outer's 3 ms");
    }
}
