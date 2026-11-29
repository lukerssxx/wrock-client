package wrock.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.module.render.NoRender;

/**
 * Target: {@code ScreenEffectRenderer}'s private static {@code renderFire}, {@code renderWater}
 * and {@code renderTex} (in-wall block overlay) (verified in 1.21.11), HEAD, cancellable.
 * NoRender skips them.
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
    private static NoRender wrock$noRender() {
        return WrockClient.isReady() ? WrockClient.get().modules().get(NoRender.class) : null;
    }

    @Inject(method = "renderFire", at = @At("HEAD"), cancellable = true)
    private static void wrock$fire(PoseStack poseStack, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
        NoRender n = wrock$noRender();
        if (n != null && n.fire()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderWater", at = @At("HEAD"), cancellable = true)
    private static void wrock$water(Minecraft mc, PoseStack poseStack, MultiBufferSource buffers, CallbackInfo ci) {
        NoRender n = wrock$noRender();
        if (n != null && n.water()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderTex", at = @At("HEAD"), cancellable = true)
    private static void wrock$inWall(TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffers, CallbackInfo ci) {
        NoRender n = wrock$noRender();
        if (n != null && n.inWall()) {
            ci.cancel();
        }
    }
}
