package wrock.scan;

import java.util.Arrays;
import java.util.function.Predicate;

/** BlockESP / Search scan: positions of every block matching a predicate (capped per chunk). */
public final class BlockMatchScan {
    public static final int MAX_PER_CHUNK = 2048;

    private BlockMatchScan() {
    }

    /**
     * @return packed positions ({@link Pos}) in ascending Y order (so the first and last entries
     *         bound the chunk's matches vertically), or null if none
     */
    public static <S> long[] scan(BlockSource<S> src, Predicate<S> match) {
        long[] out = new long[32];
        int n = 0;
        int baseX = src.chunkX() * 16;
        int baseZ = src.chunkZ() * 16;
        for (int s = 0; s < src.sectionCount() && n < MAX_PER_CHUNK; s++) {
            if (!src.hasSection(s) || !src.sectionMaybeHas(s, match)) {
                continue;
            }
            int sy = src.minY() + s * 16;
            for (int y = 0; y < 16 && n < MAX_PER_CHUNK; y++) {
                for (int z = 0; z < 16 && n < MAX_PER_CHUNK; z++) {
                    for (int x = 0; x < 16 && n < MAX_PER_CHUNK; x++) {
                        if (match.test(src.get(s, x, y, z))) {
                            if (n == out.length) {
                                out = Arrays.copyOf(out, n * 2);
                            }
                            out[n++] = Pos.pack(baseX + x, sy + y, baseZ + z);
                        }
                    }
                }
            }
        }
        return n == 0 ? null : Arrays.copyOf(out, n);
    }
}
