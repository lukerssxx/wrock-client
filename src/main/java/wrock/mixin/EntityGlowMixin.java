package wrock.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wrock.core.WrockClient;
import wrock.module.render.Esp;

/**
 * Target: {@code Entity.getTeamColor()} (verified in 1.21.11), HEAD, cancellable.
 * The entity outline (glow) shader is tinted with the team color. ESP's Glow mode supplies its
 * own color here. On the integrated server this method is never used for rendering, so the
 * override has no gameplay effect.
 */
@Mixin(Entity.class)
public abstract class EntityGlowMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void wrock$espColor(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (WrockClient.isReady() && self.level().isClientSide()) {
            int c = WrockClient.get().modules().get(Esp.class).glowColor(self);
            if (c != 0) {
                cir.setReturnValue(c & 0xFFFFFF);
            }
        }
    }
}
