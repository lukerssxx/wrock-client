package wrock.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.event.events.ChatEvent;

/**
 * Target: {@code net.minecraft.client.multiplayer.ClientPacketListener}.
 * <ul>
 *   <li>{@code sendChat(String)} HEAD, cancellable: posts {@link ChatEvent.Send}. Wrock's
 *   {@code .} commands cancel it here, so they never reach the server. If a listener rewrites the
 *   message, the original call is cancelled and the new text sent once (reentrancy-guarded).</li>
 *   <li>{@code handleMovePlayer} / {@code handleRotatePlayer} TAIL: the server set our rotation
 *   (teleport, or an explicit rotate). Re-syncs the RotationManager. TAIL only runs on the main
 *   thread: the netty-thread pass throws {@code RunningOnDifferentThreadException} first.</li>
 * </ul>
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Unique
    private boolean wrock$resending;

    @Shadow
    public abstract void sendChat(String message);

    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
    private void wrock$onSendChat(String message, CallbackInfo ci) {
        if (wrock$resending || !WrockClient.isReady()) {
            return;
        }
        ChatEvent.Send event = WrockClient.get().bus().post(new ChatEvent.Send(message));
        if (event.isCancelled()) {
            ci.cancel();
        } else if (!event.message().equals(message)) {
            ci.cancel();
            wrock$resending = true;
            try {
                sendChat(event.message());
            } finally {
                wrock$resending = false;
            }
        }
    }

    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void wrock$afterMovePlayer(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        if (WrockClient.isReady()) {
            WrockClient.get().onServerRotation();
        }
    }

    /** TAIL of {@code handleSetTime}: feeds the TPS estimate (main thread). */
    @Inject(method = "handleSetTime", at = @At("TAIL"))
    private void wrock$afterSetTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
        if (WrockClient.isReady()) {
            WrockClient.get().tps().onTimeUpdate(packet.gameTime());
        }
    }

    @Inject(method = "handleRotatePlayer", at = @At("TAIL"))
    private void wrock$afterRotatePlayer(ClientboundPlayerRotationPacket packet, CallbackInfo ci) {
        if (WrockClient.isReady()) {
            WrockClient.get().onServerRotation();
        }
    }
}
