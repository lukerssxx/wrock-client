package wrock.mixin;

import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.module.render.Freecam;

/**
 * Target: {@code KeyboardInput.tick()} (verified in 1.21.11), TAIL. While Freecam is on, the
 * pressed keys are handed to Freecam and the player's input is cleared, so the player stands
 * still. Extends {@link ClientInput} to reach its protected {@code moveVector}.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("TAIL"))
    private void wrock$freecamInput(CallbackInfo ci) {
        if (!WrockClient.isReady()) {
            return;
        }
        Freecam f = WrockClient.get().modules().get(Freecam.class);
        if (f.isEnabled()) {
            f.setInput(this.keyPresses);
            this.keyPresses = Input.EMPTY;
            this.moveVector = Vec2.ZERO;
        }
    }
}
