package wrock.mixin;

import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;

/**
 * Target: {@code ChunkSectionsToRender.renderGroup(ChunkSectionLayerGroup, GpuSampler)} (verified in
 * 1.21.11), RETURN, for the TRIPWIRE group: the last terrain group, drawn after translucent
 * terrain inside the main frame pass.
 * Why: 1.21.11 builds frames with a frame graph. Anything drawn outside the main pass (e.g. from
 * Fabric's {@code BEFORE_DEBUG_RENDER}, which fires during extraction) is wiped by the frame's
 * clear pass. This is the latest point that is still inside the main pass with the camera's
 * model-view, projection and fog bound, so world overlays draw on top of water and glass.
 * With Sodium this method may not run; WrockClient then falls back to Fabric's
 * {@code BEFORE_TRANSLUCENT}.
 */
@Mixin(ChunkSectionsToRender.class)
public abstract class ChunkSectionsToRenderMixin {
    @Inject(method = "renderGroup", at = @At("RETURN"))
    private void wrock$afterTerrain(ChunkSectionLayerGroup group, GpuSampler sampler, CallbackInfo ci) {
        if (group == ChunkSectionLayerGroup.TRIPWIRE && WrockClient.isReady()) {
            WrockClient.get().renderWorldOverlays(true);
        }
    }
}
