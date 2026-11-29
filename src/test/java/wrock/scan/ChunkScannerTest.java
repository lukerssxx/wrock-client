package wrock.scan;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;

class ChunkScannerTest {
    /** Snapshots come from this map; jobs run when we say so. */
    final Map<Long, ArraySource> world = new HashMap<>();
    final List<Runnable> jobs = new ArrayList<>();
    boolean rejectNext;
    final Executor worker = r -> {
        if (rejectNext) {
            rejectNext = false;
            throw new RejectedExecutionException("full");
        }
        jobs.add(r);
    };
    final ChunkScanner<String> scanner = new ChunkScanner<>(new ChunkScanner.Snapshotter<>() {
        @Override
        public BlockSource<String> snapshot(int cx, int cz, java.util.function.Predicate<String> interest) {
            return world.get(ChunkScanner.key(cx, cz));
        }

        @Override
        public List<Long> loadedChunks() {
            return new ArrayList<>(world.keySet());
        }
    }, worker);

    void runJobs() {
        List<Runnable> copy = new ArrayList<>(jobs);
        jobs.clear();
        copy.forEach(Runnable::run);
    }

    ArraySource chunk(int cx, int cz) {
        ArraySource s = new ArraySource(cx, cz, -64, 24);
        world.put(ChunkScanner.key(cx, cz), s);
        return s;
    }

    @Test
    void keysRoundTrip() {
        for (int[] c : new int[][] {{0, 0}, {-1, 5}, {123456, -98765}, {-30000000 / 16, 30000000 / 16}}) {
            long k = ChunkScanner.key(c[0], c[1]);
            assertEquals(c[0], ChunkScanner.keyX(k));
            assertEquals(c[1], ChunkScanner.keyZ(k));
        }
    }

    @Test
    void scansOnLoadOnlyWhenActiveAndOffThread() {
        chunk(0, 0).set(1, 70, 2, "torch");
        var ch = scanner.register("lights", "torch"::equals, src -> BlockMatchScan.scan(src, "torch"::equals));
        scanner.onChunkLoad(0, 0);
        assertTrue(jobs.isEmpty(), "inactive channel: nothing queued");
        ch.activate();       // queues a rescan of loaded chunks
        scanner.tick();      // submits them
        assertEquals(1, jobs.size());
        assertTrue(ch.results().isEmpty(), "nothing computed until the worker runs");
        runJobs();
        long[] pos = ch.results().get(ChunkScanner.key(0, 0));
        assertArrayEquals(new long[] {Pos.pack(1, 70, 2)}, pos);
    }

    @Test
    void worldChangeDiscardsStaleJobs() {
        chunk(0, 0).set(0, 0, 0, "torch");
        var ch = scanner.register("lights", "torch"::equals, src -> BlockMatchScan.scan(src, "torch"::equals));
        ch.activate();
        scanner.tick();
        scanner.clear();     // world changed while the job was queued
        runJobs();
        assertTrue(ch.results().isEmpty(), "stale generation result dropped");
    }

    @Test
    void blockUpdatesAreCoalescedAndRescanned() {
        ArraySource c = chunk(2, 3);
        var ch = scanner.register("lights", "torch"::equals, src -> BlockMatchScan.scan(src, "torch"::equals));
        ch.activate();
        scanner.tick();
        runJobs();
        assertNull(ch.results().get(ChunkScanner.key(2, 3)));
        c.set(5, 64, 5, "torch");
        for (int i = 0; i < 10; i++) {
            scanner.onBlockUpdate(2, 3);
        }
        assertEquals(1, scanner.pendingChunks(), "ten updates, one pending rescan");
        scanner.tick();
        assertEquals(1, jobs.size());
        runJobs();
        assertEquals(1, ch.results().get(ChunkScanner.key(2, 3)).length);
    }

    @Test
    void fullQueueRequeuesInsteadOfDropping() {
        chunk(0, 0).set(0, 0, 0, "torch");
        var ch = scanner.register("lights", "torch"::equals, src -> BlockMatchScan.scan(src, "torch"::equals));
        ch.activate();
        rejectNext = true;
        scanner.tick();
        assertEquals(1, scanner.rejectedJobs());
        assertEquals(1, scanner.pendingChunks(), "rejected chunk kept for retry");
        scanner.tick();
        runJobs();
        assertNotNull(ch.results().get(ChunkScanner.key(0, 0)));
    }

    @Test
    void unloadAndDeactivateDropResults() {
        chunk(0, 0).set(0, 0, 0, "torch");
        var ch = scanner.register("lights", "torch"::equals, src -> BlockMatchScan.scan(src, "torch"::equals));
        ch.activate();
        scanner.tick();
        runJobs();
        assertEquals(1, ch.results().size());
        scanner.onChunkUnload(0, 0);
        assertTrue(ch.results().isEmpty());
        ch.refresh();
        scanner.tick();
        runJobs();
        assertEquals(1, ch.results().size());
        ch.deactivate();
        assertTrue(ch.results().isEmpty());
    }

    @Test
    void scanErrorsAreContained() {
        chunk(0, 0).set(0, 0, 0, "torch");
        var bad = scanner.register("bad", s -> true, src -> { throw new IllegalStateException("boom"); });
        var good = scanner.register("good", "torch"::equals, src -> BlockMatchScan.scan(src, "torch"::equals));
        bad.activate();
        good.activate();
        scanner.tick();
        runJobs();
        assertNotNull(good.results().get(ChunkScanner.key(0, 0)), "one channel failing doesn't stop others");
    }
}
