package wrock.event.events;

import net.minecraft.world.level.chunk.LevelChunk;
import wrock.event.Event;

/** A chunk was loaded into the client level. Use it to queue snapshot scans, not to scan inline. */
public final class ChunkLoadEvent extends Event {
    private final LevelChunk chunk;

    public ChunkLoadEvent(LevelChunk chunk) {
        this.chunk = chunk;
    }

    public LevelChunk chunk() { return chunk; }
}
