package wrock.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.event.events.AttackEntityEvent;

/**
 * Target: {@code MultiPlayerGameMode.attack(Player, Entity)} (verified in 1.21.11), HEAD,
 * cancellable. Posts {@link AttackEntityEvent} before the attack packet is sent. Every
 * client-initiated attack goes through here.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void wrock$onAttack(Player player, Entity target, CallbackInfo ci) {
        if (WrockClient.isReady() && WrockClient.get().bus().post(new AttackEntityEvent(target)).isCancelled()) {
            ci.cancel();
        }
    }
}
