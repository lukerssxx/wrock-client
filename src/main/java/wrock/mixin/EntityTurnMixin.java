package wrock.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.module.render.Freecam;

/**
 * Target: {@code Entity.turn(double, double)} (verified in 1.21.11; called by
 * {@code MouseHandler.turnPlayer}), HEAD, cancellable. While Freecam is on, mouse movement for the
 * local player turns the free camera instead.
 */
@Mixin(Entity.class)
public abstract class EntityTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void wrock$freecamTurn(double dx, double dy, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && WrockClient.isReady()) {
            Freecam f = WrockClient.get().modules().get(Freecam.class);
            if (f.isEnabled()) {
                f.turn(dx, dy);
                ci.cancel();
            }
        }
    }
}
