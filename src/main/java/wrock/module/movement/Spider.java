package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

/** Climb walls: walking into a wall carries you up it, like a ladder. */
@Module.Info(name = "Spider", description = "Climb walls by walking into them.", category = Category.MOVEMENT)
public final class Spider extends Module {
    private final NumberSetting speed = add(new NumberSetting("Speed", "Climb blocks per tick", 0.2, 0.1, 1.0, 0.05));

    @Override
    protected void onTick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !p.horizontalCollision || p.isShiftKeyDown() || p.input.getMoveVector().lengthSquared() == 0) {
            return;
        }
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, Math.max(v.y, speed.value()), v.z);
        p.resetFallDistance();
    }
}
