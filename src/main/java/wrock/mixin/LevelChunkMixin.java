package wrock.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wrock.core.WrockClient;
import wrock.event.events.BlockUpdateEvent;

/**
 * Target: {@code LevelChunk.setBlockState(BlockPos, BlockState, int)} (verified in 1.21.11), RETURN.
 * Every client-side block change ends up here: server block updates, section updates and
 * local predictions. The method returns the old state when something changed (null otherwise),
 * which gives an exact old/new pair. Client level only: in singleplayer the integrated server's
 * chunks use this class too.
 */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Shadow @Final Level level;

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void wrock$onSetBlockState(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> cir) {
        BlockState old = cir.getReturnValue();
        if (old != null && level.isClientSide() && WrockClient.isReady()
                && WrockClient.get().bus().hasListeners(BlockUpdateEvent.class)) {
            WrockClient.get().bus().post(new BlockUpdateEvent(pos, old, state));
        }
    }
}
