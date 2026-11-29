package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import wrock.scan.ChunkScanner;

import java.util.Arrays;
import java.util.Map;

/**
 * Nearest-first view over a scan channel's results. The chunk keys are re-sorted by distance to
 * the player at most once a second (on the tick thread, not per frame), so render loops walk
 * near chunks first and a "max rendered" cap keeps the closest results.
 */
final class ScanView<R> {
    private final ChunkScanner<?>.Channel<R> channel;
    private long[] keys = new long[0];
    private int count;
    private long lastSort;

    ScanView(ChunkScanner<?>.Channel<R> channel) {
        this.channel = channel;
    }

    /** Re-sorts if the last sort is older than one second. Call from the client tick. */
    void maybeSort() {
        long now = System.currentTimeMillis();
        if (now - lastSort < 1000) {
            return;
        }
        lastSort = now;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            count = 0;
            return;
        }
        int pcx = p.getBlockX() >> 4;
        int pcz = p.getBlockZ() >> 4;
        Map<Long, R> results = channel.results();
        long[] k = new long[results.size() + 8];
        int n = 0;
        for (Long key : results.keySet()) {
            if (n == k.length) {
                k = Arrays.copyOf(k, n * 2);
            }
            k[n++] = key;
        }
        // Sort by squared chunk distance (boxed comparator avoided: encode distance in a parallel sort).
        long[] dist = new long[n];
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) {
            int dx = ChunkScanner.keyX(k[i]) - pcx;
            int dz = ChunkScanner.keyZ(k[i]) - pcz;
            dist[i] = (long) dx * dx + (long) dz * dz;
            idx[i] = i;
        }
        Arrays.sort(idx, (a, b) -> Long.compare(dist[a], dist[b]));
        long[] sorted = new long[n];
        for (int i = 0; i < n; i++) {
            sorted[i] = k[idx[i]];
        }
        keys = sorted;
        count = n;
    }

    int size() { return count; }

    long key(int i) { return keys[i]; }

    /** @return the current result for the i-th nearest chunk (may be null if it was rescanned empty) */
    R get(int i) { return channel.results().get(keys[i]); }

    void invalidate() {
        lastSort = 0;
    }
}
