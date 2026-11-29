package wrock.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import wrock.core.WrockClient;
import wrock.module.render.Xray;

/**
 * Target: {@code SectionCompiler.compile(...)} (vanilla chunk meshing; bytecode call sites
 * verified in 1.21.11). Used by Xray only:
 * <ul>
 *   <li>{@code BlockState.getRenderShape()}: INVISIBLE for blocks not on the list.</li>
 *   <li>{@code FluidState.isEmpty()}: true (no fluid) unless Xray shows fluids.</li>
 *   <li>{@code BlockState.isSolidRender()}: false, so the visibility graph doesn't cull sections
 *   behind solid blocks.</li>
 * </ul>
 * Runs on chunk-builder worker threads; Xray's accessors are thread-safe.
 */
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    private static Xray wrock$xray() {
        if (!WrockClient.isReady()) {
            return null;
        }
        Xray x = WrockClient.get().modules().get(Xray.class);
        return x.active() ? x : null;
    }

    @WrapOperation(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getRenderShape()Lnet/minecraft/world/level/block/RenderShape;"))
    private RenderShape wrock$xrayShape(BlockState state, Operation<RenderShape> original) {
        Xray x = wrock$xray();
        if (x != null && !x.isShown(state)) {
            return RenderShape.INVISIBLE;
        }
        return original.call(state);
    }

    @ModifyExpressionValue(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/material/FluidState;isEmpty()Z"))
    private boolean wrock$xrayFluids(boolean empty) {
        Xray x = wrock$xray();
        return empty || (x != null && !x.showFluids());
    }

    @ModifyExpressionValue(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isSolidRender()Z"))
    private boolean wrock$xrayOcclusion(boolean solid) {
        return solid && wrock$xray() == null;
    }
}
