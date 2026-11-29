package wrock.mixin;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.event.events.PacketEvent;

/**
 * Target: {@code net.minecraft.network.Connection}.
 * <ul>
 *   <li>{@code send(Packet, ChannelFutureListener, boolean)} HEAD, cancellable: every outbound
 *   path ({@code send(Packet)}, {@code send(Packet, listener)}) delegates here. Posts
 *   {@link PacketEvent.Send}.</li>
 *   <li>{@code channelRead0(ChannelHandlerContext, Packet)} HEAD, cancellable: inbound, on the
 *   netty thread, before the packet is queued for the main thread. Posts
 *   {@link PacketEvent.Receive}.</li>
 * </ul>
 * <p><b>Client side only:</b> in singleplayer the integrated server's connections use this same
 * class. Only connections whose {@code receiving} flow is {@code CLIENTBOUND} (our end) post
 * events, so server-side traffic never shows up as client events on the server thread.</p>
 * <p>A replaced packet is re-dispatched once through the same method with a guard, so it isn't
 * posted twice.</p>
 */
@Mixin(Connection.class)
public abstract class ConnectionMixin {
    @Shadow @Final private PacketFlow receiving;
    @Unique private static final ThreadLocal<Boolean> WROCK_REENTRY = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Shadow
    public abstract void send(Packet<?> packet, ChannelFutureListener listener, boolean flush);

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",
            at = @At("HEAD"), cancellable = true)
    private void wrock$onSend(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
        if (receiving != PacketFlow.CLIENTBOUND || !WrockClient.isReady() || WROCK_REENTRY.get()) {
            return;
        }
        if (!WrockClient.get().bus().hasListeners(PacketEvent.Send.class)) {
            return;
        }
        PacketEvent.Send event = WrockClient.get().bus().post(new PacketEvent.Send(packet));
        if (event.isCancelled()) {
            ci.cancel();
        } else if (event.packet() != packet) {
            ci.cancel();
            WROCK_REENTRY.set(Boolean.TRUE);
            try {
                send(event.packet(), listener, flush);
            } finally {
                WROCK_REENTRY.set(Boolean.FALSE);
            }
        }
    }

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"), cancellable = true)
    private void wrock$onReceive(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        if (receiving != PacketFlow.CLIENTBOUND || !WrockClient.isReady() || WROCK_REENTRY.get()) {
            return;
        }
        if (!WrockClient.get().bus().hasListeners(PacketEvent.Receive.class)) {
            return;
        }
        PacketEvent.Receive event = WrockClient.get().bus().post(new PacketEvent.Receive(packet));
        if (event.isCancelled()) {
            ci.cancel();
        } else if (event.packet() != packet) {
            ci.cancel();
            WROCK_REENTRY.set(Boolean.TRUE);
            try {
                ((ConnectionInvoker) this).wrock$channelRead0(ctx, event.packet());
            } finally {
                WROCK_REENTRY.set(Boolean.FALSE);
            }
        }
    }
}
