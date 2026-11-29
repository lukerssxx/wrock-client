package wrock.event.events;

import net.minecraft.network.protocol.Packet;
import wrock.event.CancellableEvent;

/**
 * A packet crossing the client connection. Listeners may cancel it (drop) or replace it with
 * {@link #setPacket}. {@link Send} is outbound, {@link Receive} is inbound and runs on the
 * netty thread before the packet is handed to the main thread.
 */
public abstract class PacketEvent extends CancellableEvent {
    private Packet<?> packet;

    protected PacketEvent(Packet<?> packet) {
        this.packet = packet;
    }

    public Packet<?> packet() { return packet; }

    /** Replaces the packet that will be sent or handled. */
    public void setPacket(Packet<?> packet) { this.packet = packet; }

    /** Outbound packet. */
    public static final class Send extends PacketEvent {
        public Send(Packet<?> packet) { super(packet); }
    }

    /** Inbound packet. */
    public static final class Receive extends PacketEvent {
        public Receive(Packet<?> packet) { super(packet); }
    }
}
