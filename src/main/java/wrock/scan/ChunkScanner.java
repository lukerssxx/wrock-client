package wrock.scan;

import wrock.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * Background chunk scanning, shared by LightESP, BaseFinder, BlockESP and Search.
 *
 * <h2>Threading</h2>
 * <ul>
 *   <li>The client thread only <b>snapshots</b> (copies the palette containers of sections that
 *   could contain something a channel wants, checked through the palette) and submits a job.
 *   No scanning happens on the client or render thread.</li>
 *   <li>One worker thread with a <b>bounded queue</b> ({@link #QUEUE_CAPACITY}). If the queue
 *   is full, the chunk is remembered and re-submitted later, never silently dropped.</li>
 *   <li>Results are immutable values in a {@link ConcurrentHashMap} per channel, so readers
 *   never block.</li>
 *   <li>Every job carries the <b>generation</b> it was created in. {@link #clear()} (world
 *   change) bumps it, empties the queue and the results, and stale jobs that finish later are
 *   discarded.</li>
 * </ul>
 *
 * <h2>Invalidation</h2>
 * Chunk load: scan. Block update: the chunk is marked dirty and rescanned on a later
 * {@link #tick} (coalesced, rate-limited). Unload: results removed. Channel settings change:
 * {@link Channel#refresh()} rescans everything loaded.
 *
 * @param <S> block state type
 */
public final class ChunkScanner<S> {
    public static final int QUEUE_CAPACITY = 512;
    /** Dirty/pending chunks re-snapshotted per tick at most. */
    public static final int RESUBMITS_PER_TICK = 32;

    /** Scan logic for one feature. {@link #scan} runs on the worker thread. */
    public interface ScanFunction<S, R> {
        /** @return the result for this chunk, or null if nothing relevant was found */
        R scan(BlockSource<S> chunk);
    }

    /** Supplies snapshots on the client thread. */
    public interface Snapshotter<S> {
        /**
         * @param interest only sections that may contain a matching state need to be copied
         * @return the snapshot, or null if the chunk isn't loaded anymore
         */
        BlockSource<S> snapshot(int chunkX, int chunkZ, Predicate<S> interest);

        /** @return keys of all currently loaded chunks (for full rescans) */
        List<Long> loadedChunks();
    }

    /** One feature's registration: what it wants, how to scan, and its results. */
    public final class Channel<R> {
        private final String name;
        private final ScanFunction<S, R> function;
        private volatile Predicate<S> interest;
        private volatile boolean active;
        private final Map<Long, R> results = new ConcurrentHashMap<>();
        private final AtomicLong scanned = new AtomicLong();

        private Channel(String name, Predicate<S> interest, ScanFunction<S, R> function) {
            this.name = name;
            this.interest = interest;
            this.function = function;
        }

        public String name() { return name; }

        /** @return chunk key to result. Live view, safe to iterate from any thread. */
        public Map<Long, R> results() { return Collections.unmodifiableMap(results); }

        /** @return chunks scanned by this channel since it was activated */
        public long scannedCount() { return scanned.get(); }

        public boolean isActive() { return active; }

        /** Starts scanning (all loaded chunks are queued). */
        public void activate() {
            if (!active) {
                active = true;
                rescanAll();
            }
        }

        /** Stops scanning and drops results. */
        public void deactivate() {
            active = false;
            results.clear();
        }

        /** Changes what this channel looks for and rescans everything. */
        public void setInterest(Predicate<S> interest) {
            this.interest = interest;
            refresh();
        }

        /** Rescans all loaded chunks (e.g. after a settings change). Old results stay until replaced. */
        public void refresh() {
            if (active) {
                rescanAll();
            }
        }

        Predicate<S> interest() { return interest; }

        void accept(long key, R result) {
            scanned.incrementAndGet();
            if (result == null) {
                results.remove(key);
            } else {
                results.put(key, result);
            }
        }

        void remove(long key) {
            results.remove(key);
        }

        ScanFunction<S, R> function() { return function; }
    }

    private final Snapshotter<S> snapshotter;
    private final Executor worker;
    private final ArrayBlockingQueue<Runnable> queue;
    private final List<Channel<?>> channels = new CopyOnWriteArrayList<>();
    /** Chunks waiting for a (re)scan: dirty after block updates, or rejected by a full queue. */
    private final java.util.LinkedHashSet<Long> pending = new java.util.LinkedHashSet<>();
    private volatile long generation;
    private final AtomicLong completed = new AtomicLong();
    private final AtomicLong rejected = new AtomicLong();

    /** Creates a scanner with its own daemon worker thread. */
    public ChunkScanner(Snapshotter<S> snapshotter) {
        this.snapshotter = snapshotter;
        this.queue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
        ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, queue, r -> {
            Thread t = new Thread(r, "Wrock-ChunkScanner");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY + 1);
            return t;
        });
        this.worker = pool;
    }

    /** Test constructor: run jobs on {@code worker} (e.g. directly). */
    public ChunkScanner(Snapshotter<S> snapshotter, Executor worker) {
        this.snapshotter = snapshotter;
        this.queue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
        this.worker = worker;
    }

    /** Registers a channel (inactive until {@link Channel#activate()}). */
    public <R> Channel<R> register(String name, Predicate<S> interest, ScanFunction<S, R> function) {
        Channel<R> c = new Channel<>(name, interest, function);
        channels.add(c);
        return c;
    }

    public static long key(int chunkX, int chunkZ) {
        return (long) chunkX & 0xFFFFFFFFL | ((long) chunkZ & 0xFFFFFFFFL) << 32;
    }

    public static int keyX(long key) {
        return (int) key;
    }

    public static int keyZ(long key) {
        return (int) (key >>> 32);
    }

    // ---------------------------------------------------------------- client-thread API

    /** A chunk was loaded: snapshot and queue it for every active channel. */
    public void onChunkLoad(int chunkX, int chunkZ) {
        submit(key(chunkX, chunkZ));
    }

    /** A block changed: rescan its chunk soon (coalesced). */
    public void onBlockUpdate(int chunkX, int chunkZ) {
        if (anyActive()) {
            synchronized (pending) {
                pending.add(key(chunkX, chunkZ));
            }
        }
    }

    /** A chunk unloaded: forget its results. */
    public void onChunkUnload(int chunkX, int chunkZ) {
        long k = key(chunkX, chunkZ);
        synchronized (pending) {
            pending.remove(k);
        }
        for (Channel<?> c : channels) {
            c.remove(k);
        }
    }

    /** World change: invalidate everything in flight. */
    public void clear() {
        generation++;
        queue.clear();
        synchronized (pending) {
            pending.clear();
        }
        for (Channel<?> c : channels) {
            c.results.clear();
        }
    }

    /** Once per client tick: re-submit dirty and previously rejected chunks (rate-limited). */
    public void tick() {
        List<Long> batch = new ArrayList<>();
        synchronized (pending) {
            var it = pending.iterator();
            while (it.hasNext() && batch.size() < RESUBMITS_PER_TICK && queue.remainingCapacity() > batch.size()) {
                batch.add(it.next());
                it.remove();
            }
        }
        for (long k : batch) {
            submit(k);
        }
    }

    private boolean anyActive() {
        for (Channel<?> c : channels) {
            if (c.active) {
                return true;
            }
        }
        return false;
    }

    private void rescanAll() {
        List<Long> loaded = snapshotter.loadedChunks();
        synchronized (pending) {
            pending.addAll(loaded);
        }
    }

    private void submit(long key) {
        List<Channel<?>> active = new ArrayList<>();
        for (Channel<?> c : channels) {
            if (c.active) {
                active.add(c);
            }
        }
        if (active.isEmpty()) {
            return;
        }
        Predicate<S> union = s -> {
            for (Channel<?> c : active) {
                if (c.interest().test(s)) {
                    return true;
                }
            }
            return false;
        };
        BlockSource<S> snap = snapshotter.snapshot(keyX(key), keyZ(key), union);
        if (snap == null) {
            return;
        }
        long gen = generation;
        Runnable job = () -> run(snap, active, gen);
        try {
            worker.execute(job);
        } catch (RejectedExecutionException e) {
            rejected.incrementAndGet();
            synchronized (pending) {
                pending.add(key); // retried on a later tick
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void run(BlockSource<S> snap, List<Channel<?>> active, long gen) {
        for (Channel c : active) {
            if (gen != generation) {
                return; // world changed while queued
            }
            if (!c.active) {
                continue;
            }
            Object result;
            try {
                result = c.function().scan(snap);
            } catch (RuntimeException e) {
                Log.error("Chunk scan '{}' failed for chunk {},{}", c.name(), snap.chunkX(), snap.chunkZ(), e);
                continue;
            }
            if (gen == generation && c.active) {
                c.accept(snap.key(), result);
            }
        }
        completed.incrementAndGet();
    }

    /** @return jobs finished since start */
    public long completedJobs() { return completed.get(); }

    /** @return submissions bounced by a full queue (they were re-queued) */
    public long rejectedJobs() { return rejected.get(); }

    /** @return jobs waiting in the worker queue */
    public int queued() { return queue.size(); }

    /** @return chunks waiting to be (re)submitted */
    public int pendingChunks() {
        synchronized (pending) {
            return pending.size();
        }
    }
}
