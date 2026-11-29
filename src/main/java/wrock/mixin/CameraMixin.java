package wrock.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.module.render.Freecam;

/**
 * Target: {@code Camera.setup(Level, Entity, boolean detached, boolean mirror, float)} (verified in
 * 1.21.11), TAIL. While Freecam is on, the camera uses Freecam's position and rotation and is
 * marked detached, so the local player's model renders.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean detached;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void wrock$freecam(Level level, Entity entity, boolean thirdPerson, boolean mirror, float pt, CallbackInfo ci) {
        if (!WrockClient.isReady()) {
            return;
        }
        Freecam f = WrockClient.get().modules().get(Freecam.class);
        if (f.isEnabled()) {
            detached = true;
            setRotation(f.yaw(), f.pitch());
            setPosition(f.x(pt), f.y(pt), f.z(pt));
        }
    }
}
