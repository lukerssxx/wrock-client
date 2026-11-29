package wrock.scan;

import java.util.Arrays;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * LightESP's scan: finds light-emitting blocks in a chunk snapshot and counts them in 8x8x8
 * density buckets.
 *
 * <p>Sections whose palette can't contain a light source are skipped without reading a single
 * block ({@link BlockSource#sectionMaybeHas}). The lit-state set is precomputed on the client
 * thread from every block state with luminance &ge; the threshold.</p>
 */
public final class LightScan {
    /** Per-chunk cap so a lava ocean can't blow up memory. */
    public static final int MAX_PER_CHUNK = 4096;

    /**
     * @param positions  packed world positions ({@link Pos})
     * @param categories color category per position
     * @param buckets    light count per 8x8x8 bucket: index = layer * 4 + (localX/8) * 2 + (localZ/8)
     * @param minY       world Y of bucket layer 0
     */
    public record Result(int chunkX, int chunkZ, long[] positions, byte[] categories, int[] buckets, int minY) {
        public int layers() { return buckets.length / 4; }

        /** @return world X of bucket {@code i}'s min corner */
        public int bucketX(int i) { return chunkX * 16 + ((i >> 1) & 1) * 8; }
        public int bucketZ(int i) { return chunkZ * 16 + (i & 1) * 8; }
        public int bucketY(int i) { return minY + (i >> 2) * 8; }
    }

    private LightScan() {
    }

    /**
     * @param lit      whether a state emits enough light
     * @param category color category (0-based) for a lit state
     * @return the result, or null if the chunk has no lights
     */
    public static <S> Result scan(BlockSource<S> src, Predicate<S> lit, ToIntFunction<S> category) {
        long[] pos = new long[64];
        byte[] cat = new byte[64];
        int n = 0;
        int[] buckets = new int[src.sectionCount() * 2 * 4];
        int baseX = src.chunkX() * 16;
        int baseZ = src.chunkZ() * 16;
        for (int s = 0; s < src.sectionCount(); s++) {
            if (!src.hasSection(s) || !src.sectionMaybeHas(s, lit)) {
                continue;
            }
            int sy = src.minY() + s * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        S state = src.get(s, x, y, z);
                        if (!lit.test(state)) {
                            continue;
                        }
                        buckets[(s * 2 + (y >> 3)) * 4 + (x >> 3) * 2 + (z >> 3)]++;
                        if (n == MAX_PER_CHUNK) {
                            continue;
                        }
                        if (n == pos.length) {
                            pos = Arrays.copyOf(pos, n * 2);
                            cat = Arrays.copyOf(cat, n * 2);
                        }
                        pos[n] = Pos.pack(baseX + x, sy + y, baseZ + z);
                        cat[n] = (byte) category.applyAsInt(state);
                        n++;
                    }
                }
            }
        }
        if (n == 0) {
            return null;
        }
        return new Result(src.chunkX(), src.chunkZ(), Arrays.copyOf(pos, n), Arrays.copyOf(cat, n), buckets, src.minY());
    }
}
