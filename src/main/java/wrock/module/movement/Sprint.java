package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import wrock.mixin.LocalPlayerAccessor;
import wrock.module.Category;
import wrock.module.Module;

/**
 * Keeps the player sprinting whenever vanilla would let them start.
 *
 * <p>Calls vanilla's own {@code canStartSprinting()} (through {@link LocalPlayerAccessor}) and
 * sets the sprint flag directly. It doesn't hold the sprint key: with "Toggle Sprint" on,
 * {@code ToggleKeyMapping.setDown(true)} flips state on every call, so holding the key from a tick
 * hook makes sprint flicker on and off every tick.</p>
 *
 * <p>It also skips ticks where vanilla's {@code shouldStopRunSprinting()} would stop the sprint
 * again in the same tick (a full horizontal collision). Without this, Sprint and vanilla fight
 * every tick against a wall and the sprint FOV pulses.</p>
 */
@Module.Info(name = "Sprint", description = "Automatically sprints whenever vanilla allows it.", category = Category.MOVEMENT)
public final class Sprint extends Module {
    @Override
    protected void onTick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSprinting()) {
            return;
        }
        // Mirrors LocalPlayer.shouldStopRunSprinting(): don't start what vanilla stops this tick.
        if (player.horizontalCollision && !player.minorHorizontalCollision) {
            return;
        }
        if (((LocalPlayerAccessor) player).wrock$canStartSprinting()) {
            player.setSprinting(true);
        }
    }
}
