package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;

/**
 * Keeps you on top of water (and lava, if you want): in a liquid you're pushed up to the surface
 * quickly (from deep water too) and held there, so you can run across it. Sneak to dive like normal.
 */
@Module.Info(name = "Jesus", description = "Walk on water. Sneak to dive.", category = Category.MOVEMENT)
public final class Jesus extends Module {
    private final BoolSetting lava = add(new BoolSetting("Lava", "Also float on lava", false));

    @Override
    protected void onTick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.isShiftKeyDown() || p.isPassenger() || p.isFallFlying()) {
            return;
        }
        boolean liquid = p.isInWater() || lava.isOn() && p.isInLava();
        if (liquid) {
            Vec3 v = p.getDeltaMovement();
            // Fully under: come up fast so you don't drown on the way. At the surface: just hold.
            double up = p.isUnderWater() ? 0.35 : 0.12;
            p.setDeltaMovement(v.x, Math.max(v.y, up), v.z);
            p.resetFallDistance();
        }
    }
}
