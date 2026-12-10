package wrock.mixin;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wrock.core.WrockClient;
import wrock.module.perf.EntityCap;

/**
 * Target: {@code EntityRenderDispatcher.shouldRender(Entity, Frustum, double, double, double)}
 * (verified in 1.21.11), RETURN. Called once per entity per frame by
 * {@code LevelRenderer.extractVisibleEntities}. When vanilla would draw the entity, EntityCap may
 * still skip it if its spot already has too many of the same kind this frame. Runs at RETURN so
 * only entities that passed vanilla's frustum and distance checks are counted.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void wrock$entityCap(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && WrockClient.isReady()) {
            EntityCap cap = WrockClient.get().modules().get(EntityCap.class);
            if (cap.isEnabled() && cap.skip(entity)) {
                cir.setReturnValue(false);
            }
        }
    }
}
