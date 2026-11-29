package wrock.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import wrock.event.events.MoveEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;

/**
 * Target: {@code LocalPlayer.sendPosition()} (private, verified in 1.21.11).
 * HEAD: {@code PlayerUpdateEvent.Pre}, then the RotationManager swaps in the server rotation.
 * TAIL: the camera rotation is restored, then {@code PlayerUpdateEvent.Post}.
 * Why: the one place the movement packet's yaw/pitch is read, so rotation is owned in one spot.
 * <p>{@code move(MoverType, Vec3)} (LocalPlayer's override, verified in 1.21.11) HEAD,
 * {@code @ModifyVariable} on the motion: posts {@code MoveEvent}, whose listeners may change the
 * motion (TargetStrafe) or cancel the move.</p>
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "sendPosition", at = @At("HEAD"))
    private void wrock$beforeSendPosition(CallbackInfo ci) {
        if (WrockClient.isReady()) {
            WrockClient.get().beforeSendPosition((LocalPlayer) (Object) this);
        }
    }

    @Inject(method = "sendPosition", at = @At("TAIL"))
    private void wrock$afterSendPosition(CallbackInfo ci) {
        if (WrockClient.isReady()) {
            WrockClient.get().afterSendPosition((LocalPlayer) (Object) this);
        }
    }

    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 wrock$onMove(Vec3 motion, MoverType type) {
        if (!WrockClient.isReady() || !WrockClient.get().bus().hasListeners(MoveEvent.class)) {
            return motion;
        }
        MoveEvent e = WrockClient.get().bus().post(MoveEvent.of(type, motion.x, motion.y, motion.z));
        if (e.isCancelled()) {
            return Vec3.ZERO;
        }
        if (e.x() == motion.x && e.y() == motion.y && e.z() == motion.z) {
            return motion;
        }
        return new Vec3(e.x(), e.y(), e.z());
    }
}
