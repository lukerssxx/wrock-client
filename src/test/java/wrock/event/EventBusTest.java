package wrock.event;

import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EventBusTest {
    static final class Ping extends Event { }
    static final class Stop extends CancellableEvent {
        void reset() { resetCancelled(); }
    }

    private final List<String> errors = new ArrayList<>();
    private final EventBus bus = new EventBus((name, ev, t) -> errors.add(name + ":" + t.getMessage()));

    static final class Recorder {
        final List<String> log;
        Recorder(List<String> log) { this.log = log; }
        @Subscribe(priority = Priority.LOW) void low(Ping p) { log.add("low"); }
        @Subscribe(priority = Priority.HIGH) void high(Ping p) { log.add("high"); }
        @Subscribe void normal(Ping p) { log.add("normal"); }
    }

    @Test
    void ordersByPriorityThenRegistration() {
        List<String> log = new ArrayList<>();
        bus.register(new Recorder(log));
        bus.subscribe(Ping.class, Priority.NORMAL, e -> log.add("lambda-normal"));
        bus.subscribe(Ping.class, Priority.HIGHEST, e -> log.add("lambda-highest"));
        bus.post(new Ping());
        assertEquals(List.of("lambda-highest", "high", "normal", "lambda-normal", "low"), log);
    }

    static final class Canceller {
        final List<String> log;
        Canceller(List<String> log) { this.log = log; }
        @Subscribe(priority = 10) void first(Stop s) { log.add("first"); s.cancel(); }
        @Subscribe(priority = 5) void skipped(Stop s) { log.add("skipped"); }
        @Subscribe(priority = 0, receiveCancelled = true) void monitor(Stop s) { log.add("monitor:" + s.isCancelled()); }
    }

    @Test
    void cancellationSkipsLaterListenersUnlessOptedIn() {
        List<String> log = new ArrayList<>();
        bus.register(new Canceller(log));
        Stop s = bus.post(new Stop());
        assertTrue(s.isCancelled());
        assertEquals(List.of("first", "monitor:true"), log);
    }

    @Test
    void reusedCancellableEventIsResettable() {
        Stop s = new Stop();
        bus.subscribe(Stop.class, 0, Stop::cancel);
        assertTrue(bus.post(s).isCancelled());
        s.reset();
        assertFalse(s.isCancelled());
    }

    @Test
    void unregisterRemovesOnlyThatOwner() {
        List<String> log = new ArrayList<>();
        Recorder a = new Recorder(log);
        bus.register(a);
        EventBus.Subscription sub = bus.subscribe(Ping.class, 0, e -> log.add("lambda"));
        bus.unregister(a);
        bus.post(new Ping());
        assertEquals(List.of("lambda"), log);
        sub.unsubscribe();
        log.clear();
        bus.post(new Ping());
        assertTrue(log.isEmpty());
        assertFalse(bus.hasListeners(Ping.class));
    }

    @Test
    void doubleRegisterIsIgnored() {
        AtomicInteger n = new AtomicInteger();
        Object o = new Object() { @Subscribe void on(Ping p) { n.incrementAndGet(); } };
        bus.register(o);
        bus.register(o);
        bus.post(new Ping());
        assertEquals(1, n.get());
    }

    @Test
    void throwingListenerDoesNotStopOthers() {
        AtomicInteger after = new AtomicInteger();
        bus.subscribe(Ping.class, 10, e -> { throw new IllegalStateException("boom"); });
        bus.subscribe(Ping.class, 0, e -> after.incrementAndGet());
        bus.post(new Ping());
        assertEquals(1, after.get());
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).endsWith("boom"));
    }

    @Test
    void exactClassDispatchOnly() {
        AtomicInteger base = new AtomicInteger();
        bus.subscribe(Event.class, 0, e -> base.incrementAndGet());
        bus.post(new Ping());
        assertEquals(0, base.get());
    }

    static class Parent { final List<String> log = new ArrayList<>(); @Subscribe void on(Ping p) { log.add("parent"); } }
    static class Child extends Parent { @Override @Subscribe void on(Ping p) { log.add("child"); } }

    @Test
    void overriddenListenerRegisteredOnce() {
        Child c = new Child();
        bus.register(c);
        bus.post(new Ping());
        assertEquals(List.of("child"), c.log);
    }

    @Test
    void rejectsMalformedListener() {
        Object bad = new Object() { @Subscribe void on(String s) { } };
        assertThrows(IllegalArgumentException.class, () -> bus.register(bad));
    }

    @Test
    void staticListenerWorks() {
        StaticHolder.COUNT.set(0);
        bus.register(new StaticHolder());
        bus.post(new Ping());
        assertEquals(1, StaticHolder.COUNT.get());
    }

    static final class StaticHolder {
        static final AtomicInteger COUNT = new AtomicInteger();
        @Subscribe static void on(Ping p) { COUNT.incrementAndGet(); }
    }

    static final class Counter { long n; @Subscribe void on(Ping p) { n++; } }

    @Test
    void postDoesNotAllocate() {
        Counter c = new Counter();
        bus.register(c);
        bus.subscribe(Ping.class, 1, e -> { });
        Ping ping = new Ping();
        for (int i = 0; i < 200_000; i++) {
            bus.post(ping); // warm up / JIT
        }
        com.sun.management.ThreadMXBean mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long tid = Thread.currentThread().threadId();
        long before = mx.getThreadAllocatedBytes(tid);
        for (int i = 0; i < 100_000; i++) {
            bus.post(ping);
        }
        long allocated = mx.getThreadAllocatedBytes(tid) - before;
        // 100k posts; allow a small constant for the MXBean call itself.
        assertTrue(allocated < 16_384, "post allocated " + allocated + " bytes over 100k posts");
        assertEquals(300_000, c.n);
    }

    @Test
    void listenerAddedDuringPostTakesEffectNextPost() {
        List<String> log = new ArrayList<>();
        bus.subscribe(Ping.class, 0, e -> {
            log.add("outer");
            if (log.size() == 1) {
                bus.subscribe(Ping.class, -1, e2 -> log.add("late"));
            }
        });
        bus.post(new Ping());
        assertEquals(List.of("outer"), log);
        bus.post(new Ping());
        assertEquals(List.of("outer", "outer", "late"), log);
    }

    static final class Timed {
        @Subscribe void onPing(Ping p) { }
    }

    @Test
    void profilesEachOwnersListenersAsSections() {
        long[] clock = {0};
        wrock.util.Profiler prof = new wrock.util.Profiler(() -> clock[0] += 1_000);
        bus.setProfiler(prof, o -> o instanceof Timed ? "module.Timed" : null);
        bus.register(new Timed());
        bus.post(new Ping());
        assertNotNull(prof.section("module.Timed · EventBusTest.Ping"));
        // Owners the namer skips are not profiled.
        bus.register(new Object() {
            @Subscribe void onPing(Ping p) { }
        });
        bus.post(new Ping());
        assertEquals(1, prof.snapshot().size());
    }
}
