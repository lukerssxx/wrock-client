package wrock.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.render.Projection;

/**
 * Target: {@code LevelRenderer.renderLevel(GraphicsResourceAllocator, DeltaTracker, boolean, Camera,
 * Matrix4f viewRotation, Matrix4f projection, Matrix4f cullProjection, GpuBufferSlice, Vector4f,
 * boolean)} (verified in 1.21.11), HEAD.
 * Why: captures the exact matrices and partial tick the world is drawn with, so 2D overlays
 * project onto the 3D scene precisely (view bobbing included) and culling matches vanilla's.
 * Read-only: nothing is modified.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void wrock$captureMatrices(GraphicsResourceAllocator allocator, DeltaTracker delta, boolean outline, Camera camera,
                                       Matrix4f viewRotation, Matrix4f projection, Matrix4f cullProjection,
                                       GpuBufferSlice fog, Vector4f fogColor, boolean sky, CallbackInfo ci) {
        var pos = camera.position();
        Projection.capture(viewRotation, projection, cullProjection, pos.x, pos.y, pos.z,
                delta.getGameTimeDeltaPartialTick(false));
    }
}
