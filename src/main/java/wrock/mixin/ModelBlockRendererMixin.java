package wrock.mixin;

import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wrock.core.WrockClient;
import wrock.module.render.Xray;

/**
 * Target: private static {@code ModelBlockRenderer.shouldRenderFace(BlockAndTintGetter, BlockState,
 * boolean, Direction, BlockPos)} (verified in 1.21.11), HEAD, cancellable.
 * With Xray on, neighbors are invisible, so every face of a shown block must be drawn.
 */
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {
    @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
    private static void wrock$xrayFaces(BlockAndTintGetter level, BlockState state, boolean cull, Direction dir, BlockPos neighbor,
                                        CallbackInfoReturnable<Boolean> cir) {
        if (WrockClient.isReady()) {
            Xray x = WrockClient.get().modules().get(Xray.class);
            if (x.active() && x.isShown(state)) {
                cir.setReturnValue(true);
            }
        }
    }
}
