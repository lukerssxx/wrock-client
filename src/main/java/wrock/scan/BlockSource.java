package wrock.scan;

import java.util.function.Predicate;

/**
 * Read-only snapshot of one chunk's blocks, safe to read off the client thread. In game it wraps
 * copied {@code PalettedContainer}s ({@link McChunkSnapshot}). Tests use synthetic arrays.
 *
 * @param <S> block state type
 */
public interface BlockSource<S> {
    int chunkX();

    int chunkZ();

    /** @return world Y of section 0's bottom */
    int minY();

    int sectionCount();

    /** @return whether section {@code i} was captured (it may be skipped as empty or uninteresting) */
    boolean hasSection(int i);

    /** @return false if section {@code i} certainly contains no state matching {@code p} (palette check) */
    boolean sectionMaybeHas(int i, Predicate<S> p);

    /** @return the state at local x/z (0-15) and local y (0-15) in section {@code i} */
    S get(int i, int x, int y, int z);

    /** @return packed chunk key, same as {@code ChunkPos.asLong} */
    default long key() {
        return ChunkScanner.key(chunkX(), chunkZ());
    }
}
