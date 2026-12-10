package wrock.mixin;

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Target: {@code ServerboundMovePlayerPacket.onGround} (protected final, verified in 1.21.11).
 * Why: NoFall flips the flag on outgoing movement packets. The server reads fall damage from this
 * flag only ({@code ServerPlayer.doCheckFallDamage}), so nothing else needs to change.
 */
@Mixin(ServerboundMovePlayerPacket.class)
public interface MovePlayerPacketAccessor {
    @Mutable
    @Accessor("onGround")
    void wrock$setOnGround(boolean onGround);
}
