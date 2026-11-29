package wrock.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.event.events.KeyEvent;

/**
 * Target: {@code KeyboardHandler.keyPress(long window, int action, KeyEvent)} (1.21.9+
 * signature, verified in the 1.21.11 sources).
 * Injection: HEAD, cancellable.
 * Why: posts {@link KeyEvent} before vanilla or any open screen sees the key. Wrock keybinds
 * and the ClickGUI key work in any game state, and a listener can swallow the key.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void wrock$onKeyPress(long window, int action, net.minecraft.client.input.KeyEvent input, CallbackInfo ci) {
        if (window != Minecraft.getInstance().getWindow().handle() || !WrockClient.isReady()) {
            return;
        }
        KeyEvent event = KeyEvent.of(input.key(), input.scancode(), action, input.modifiers());
        if (WrockClient.get().bus().post(event).isCancelled()) {
            ci.cancel();
        }
    }
}
