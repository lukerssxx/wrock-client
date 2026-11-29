package wrock.scan;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

import java.util.function.Predicate;

/**
 * Snapshot of a {@link LevelChunk}: each section that is non-empty <em>and</em> whose palette may
 * contain an interesting state is copied with {@code PalettedContainer.copy()} (its own storage
 * array). The live chunk is never touched off-thread. Sections that can't match are left out
 * entirely, so a LightESP snapshot of a typical chunk copies 0-3 sections, not 24.
 */
public final class McChunkSnapshot implements BlockSource<BlockState> {
    private final int chunkX;
    private final int chunkZ;
    private final int minY;
    private final PalettedContainer<BlockState>[] sections;

    @SuppressWarnings("unchecked")
    public McChunkSnapshot(LevelChunk chunk, Predicate<BlockState> interest) {
        this.chunkX = chunk.getPos().x;
        this.chunkZ = chunk.getPos().z;
        this.minY = chunk.getMinY();
        LevelChunkSection[] live = chunk.getSections();
        this.sections = new PalettedContainer[live.length];
        for (int i = 0; i < live.length; i++) {
            LevelChunkSection s = live[i];
            if (s == null || s.hasOnlyAir() || !s.maybeHas(interest)) {
                continue;
            }
            sections[i] = s.getStates().copy();
        }
    }

    @Override public int chunkX() { return chunkX; }
    @Override public int chunkZ() { return chunkZ; }
    @Override public int minY() { return minY; }
    @Override public int sectionCount() { return sections.length; }
    @Override public boolean hasSection(int i) { return sections[i] != null; }

    @Override
    public boolean sectionMaybeHas(int i, Predicate<BlockState> p) {
        return sections[i] != null && sections[i].maybeHas(p);
    }

    @Override
    public BlockState get(int i, int x, int y, int z) {
        return sections[i].get(x, y, z);
    }
}
