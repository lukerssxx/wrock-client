package wrock.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wrock.core.WrockClient;
import wrock.module.render.Chams;
import wrock.module.render.Nametags;

/**
 * Target: {@code LivingEntityRenderer} (verified in 1.21.11).
 * <ul>
 *   <li>{@code getRenderType(state, bodyVisible, translucent, glowing)} RETURN: Chams replaces the
 *   model's render type with the see-through one (same texture).</li>
 *   <li>{@code shouldShowName(LivingEntity, double)} HEAD: hides vanilla nameplates for entities
 *   Nametags draws itself.</li>
 * </ul>
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState> {
    @Shadow
    public abstract Identifier getTextureLocation(S state);

    @Inject(method = "getRenderType", at = @At("RETURN"), cancellable = true)
    private void wrock$chams(S state, boolean bodyVisible, boolean translucent, boolean glowing, CallbackInfoReturnable<RenderType> cir) {
        if (cir.getReturnValue() != null && bodyVisible && WrockClient.isReady()
                && WrockClient.get().modules().get(Chams.class).targets(state.entityType)) {
            cir.setReturnValue(Chams.renderType(getTextureLocation(state)));
        }
    }

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
    private void wrock$hideName(T entity, double distSq, CallbackInfoReturnable<Boolean> cir) {
        if (WrockClient.isReady() && WrockClient.get().modules().get(Nametags.class).replaces(entity)) {
            cir.setReturnValue(false);
        }
    }
}
