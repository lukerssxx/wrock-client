package wrock.mixin;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.server.level.BlockDestructionProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Target: {@code LevelRenderer.destroyingBlocks} (verified in 1.21.11): block-breaking progress
 * keyed by the breaking entity's id, yours included. Why: BreakIndicators shows how far along
 * each break is.
 */
@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
    @Accessor("destroyingBlocks")
    Int2ObjectMap<BlockDestructionProgress> wrock$destroyingBlocks();
}
