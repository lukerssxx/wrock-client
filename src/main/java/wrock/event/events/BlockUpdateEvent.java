package wrock.event.events;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import wrock.event.Event;

/** A block in the client level changed from {@link #oldState()} to {@link #newState()}. */
public final class BlockUpdateEvent extends Event {
    private final BlockPos pos;
    private final BlockState oldState;
    private final BlockState newState;

    public BlockUpdateEvent(BlockPos pos, BlockState oldState, BlockState newState) {
        this.pos = pos.immutable();
        this.oldState = oldState;
        this.newState = newState;
    }

    public BlockPos pos() { return pos; }
    public BlockState oldState() { return oldState; }
    public BlockState newState() { return newState; }
}
