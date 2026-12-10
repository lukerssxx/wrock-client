package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import wrock.event.Subscribe;
import wrock.event.events.PacketEvent;
import wrock.mixin.MovePlayerPacketAccessor;
import wrock.module.Category;
import wrock.module.Module;

/**
 * Stops fall damage. While you fall, outgoing movement packets say you're on the ground, so the
 * server keeps resetting the fall before it gets long enough to hurt. Elytra flight is left
 * alone. At full terminal speed (hundreds of blocks) a tick can still cover more than three
 * blocks, so extremely long drops can chip a little health.
 */
@Module.Info(name = "NoFall", description = "No fall damage.", category = Category.MOVEMENT)
public final class NoFall extends Module {
    /** Past 2 blocks: the server's 3-block damage line is never reached. */
    private static final double THRESHOLD = 2.0;

    @Subscribe
    private void onSend(PacketEvent.Send e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && e.packet() instanceof ServerboundMovePlayerPacket packet && !packet.isOnGround()
                && MoveMath.noFallShouldFlag(p.fallDistance, p.getDeltaMovement().y, p.isFallFlying(), THRESHOLD)) {
            ((MovePlayerPacketAccessor) packet).wrock$setOnGround(true);
            p.resetFallDistance();
        }
    }
}
