package wrock.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wrock.core.WrockClient;
import wrock.module.render.Freecam;
import wrock.module.render.Fullbright;
import wrock.module.render.NoRender;
import wrock.module.render.Zoom;

/**
 * Target: {@code net.minecraft.client.renderer.GameRenderer} (all verified in 1.21.11).
 * <ul>
 *   <li>{@code close()} RETURN: frees Render3D's GPU buffers (per Fabric's custom-pipeline docs).</li>
 *   <li>{@code getFov(Camera, float, boolean)} RETURN: Zoom divides the final FOV.</li>
 *   <li>{@code bobHurt(PoseStack, float)} HEAD, cancellable: NoRender's "Hurt camera".</li>
 *   <li>{@code getNightVisionScale(LivingEntity, float)} HEAD, cancellable: Fullbright returns
 *   1.0. The lightmap then renders at full night-vision brightness (see {@code LightTextureMixin}).</li>
 *   <li>{@code renderItemInHand(float, boolean, Matrix4f)} HEAD, cancellable: no first-person
 *   hand while Freecam has detached the camera (the hand would float in front of the free camera).</li>
 * </ul>
 * Thin: each hook asks a module for a value.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "close", at = @At("RETURN"))
    private void wrock$onClose(CallbackInfo ci) {
        if (WrockClient.isReady()) {
            WrockClient.get().render3d().close();
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void wrock$zoom(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Float> cir) {
        if (WrockClient.isReady()) {
            float factor = WrockClient.get().modules().get(Zoom.class).fovFactor();
            if (factor != 1f) {
                cir.setReturnValue(cir.getReturnValue() * factor);
            }
        }
    }

    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void wrock$noHurtCam(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        if (WrockClient.isReady() && WrockClient.get().modules().get(NoRender.class).hurtCam()) {
            ci.cancel();
        }
    }

    @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
    private void wrock$noTotem(net.minecraft.world.item.ItemStack stack, CallbackInfo ci) {
        if (WrockClient.isReady() && WrockClient.get().modules().get(NoRender.class).totem()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void wrock$freecamHand(float partialTick, boolean sleeping, org.joml.Matrix4f projection, CallbackInfo ci) {
        if (WrockClient.isReady() && WrockClient.get().modules().get(Freecam.class).isEnabled()) {
            ci.cancel();
        }
    }

    @Inject(method = "getNightVisionScale", at = @At("HEAD"), cancellable = true)
    private static void wrock$fullbrightScale(LivingEntity entity, float partialTick, CallbackInfoReturnable<Float> cir) {
        if (WrockClient.isReady() && WrockClient.get().modules().get(Fullbright.class).isActive()) {
            cir.setReturnValue(1.0f);
        }
    }
}
