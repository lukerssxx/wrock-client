package wrock.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import wrock.core.WrockClient;
import wrock.module.render.Fullbright;

/**
 * Target: {@code LightTexture.updateLightTexture(float)} (verified in 1.21.11), the
 * {@code player.hasEffect(NIGHT_VISION)} check. While Fullbright is active it reports true, so
 * the lightmap takes the night-vision branch (and {@code GameRendererMixin} makes its scale
 * 1.0). Uses MixinExtras' {@code @ModifyExpressionValue} (bundled with Fabric Loader).
 */
@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
    @ModifyExpressionValue(method = "updateLightTexture",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;hasEffect(Lnet/minecraft/core/Holder;)Z", ordinal = 0))
    private boolean wrock$fullbright(boolean original) {
        return original || (WrockClient.isReady() && WrockClient.get().modules().get(Fullbright.class).isActive());
    }
}
