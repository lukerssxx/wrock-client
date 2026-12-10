package wrock.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wrock.core.WrockClient;
import wrock.module.movement.SafeWalk;

/**
 * Target: {@code Player.isStayingOnGroundSurface()} (protected, verified in 1.21.11), HEAD,
 * cancellable. Vanilla returns {@code isShiftKeyDown()}: it's what makes sneaking stop you at a
 * block edge ({@code maybeBackOffFromEdge}). SafeWalk returns true for the local player so edges
 * hold you without sneaking. Other players are never affected.
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "isStayingOnGroundSurface", at = @At("HEAD"), cancellable = true)
    private void wrock$safeWalk(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof LocalPlayer && WrockClient.isReady()
                && WrockClient.get().modules().get(SafeWalk.class).holdsEdges()) {
            cir.setReturnValue(true);
        }
    }
}
