package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import wrock.module.Category;
import wrock.module.Module;

/**
 * Jumps for you at the last moment before you'd walk off an edge, so running jumps always take
 * off from the very end of the block. Off while sneaking (so you can still step down carefully).
 */
@Module.Info(name = "Parkour", description = "Jumps automatically at the edge of a block.", category = Category.MOVEMENT)
public final class Parkour extends Module {
    @Override
    protected void onTick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !p.onGround() || p.isShiftKeyDown() || p.isPassenger() || p.isInLiquid()
                || p.input.getMoveVector().lengthSquared() == 0 || p.input.keyPresses.jump()) {
            return;
        }
        Vec3 v = p.getDeltaMovement();
        // Where the player's feet would be next tick, half a block down: nothing there = edge.
        AABB next = p.getBoundingBox().move(v.x, -0.5, v.z).deflate(0.001, 0, 0.001);
        if (p.level().noCollision(p, next)) {
            p.jumpFromGround();
        }
    }
}
