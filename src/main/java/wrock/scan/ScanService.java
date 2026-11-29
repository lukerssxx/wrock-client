package wrock.scan;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import wrock.event.EventBus;
import wrock.event.Subscribe;
import wrock.event.events.BlockUpdateEvent;
import wrock.event.events.ChunkLoadEvent;
import wrock.event.events.TickEvent;
import wrock.event.events.WorldChangeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Connects the generic {@link ChunkScanner} to the client level: Fabric chunk load/unload,
 * block updates ({@code LevelChunkMixin}), world changes and ticks. Also posts
 * {@link ChunkLoadEvent} for other listeners.
 */
public final class ScanService implements ChunkScanner.Snapshotter<BlockState> {
    private final ChunkScanner<BlockState> scanner;
    private final EventBus bus;

    public ScanService(EventBus bus) {
        this.bus = bus;
        this.scanner = new ChunkScanner<>(this);
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            bus.post(new ChunkLoadEvent(chunk));
            scanner.onChunkLoad(chunk.getPos().x, chunk.getPos().z);
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> scanner.onChunkUnload(chunk.getPos().x, chunk.getPos().z));
        bus.register(this);
    }

    public ChunkScanner<BlockState> scanner() { return scanner; }

    @Subscribe
    private void onBlockUpdate(BlockUpdateEvent e) {
        scanner.onBlockUpdate(e.pos().getX() >> 4, e.pos().getZ() >> 4);
    }

    @Subscribe
    private void onWorldChange(WorldChangeEvent e) {
        scanner.clear();
    }

    @Subscribe
    private void onTick(TickEvent.Post e) {
        scanner.tick();
    }

    @Override
    public BlockSource<BlockState> snapshot(int chunkX, int chunkZ, Predicate<BlockState> interest) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
        return chunk == null ? null : new McChunkSnapshot(chunk, interest);
    }

    /** @return keys of loaded chunks around the player, nearest first */
    @Override
    public List<Long> loadedChunks() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        List<Long> out = new ArrayList<>();
        if (level == null || p == null) {
            return out;
        }
        int r = mc.options.getEffectiveRenderDistance() + 1;
        int px = p.chunkPosition().x;
        int pz = p.chunkPosition().z;
        // Nearest first, so results near the player arrive first.
        for (int ring = 0; ring <= r; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    if (level.getChunkSource().getChunk(px + dx, pz + dz, ChunkStatus.FULL, false) != null) {
                        out.add(ChunkScanner.key(px + dx, pz + dz));
                    }
                }
            }
        }
        return out;
    }
}
