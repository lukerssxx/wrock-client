package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import wrock.event.Subscribe;
import wrock.event.events.MoveEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.NumberSetting;

/**
 * Multiplies how far you move each tick while you're walking or running. Only the move itself is
 * scaled, not your stored velocity, so the boost doesn't snowball while you're in the air.
 * Swimming, elytra flight, riding and sneaking are left alone.
 */
@Module.Info(name = "Speed", description = "Walk and run faster.", category = Category.MOVEMENT)
public final class Speed extends Module {
    private final NumberSetting multiplier = add(new NumberSetting("Multiplier", "How much faster", 1.6, 1.1, 4.0, 0.1));
    private final BoolSetting inAir = add(new BoolSetting("In air", "Also boost while jumping or falling", true));

    @Subscribe
    private void onMove(MoveEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || e.type() != MoverType.SELF || p.isPassenger() || p.isInLiquid() || p.isFallFlying()
                || p.isShiftKeyDown() || p.getAbilities().flying || p.input.getMoveVector().lengthSquared() == 0
                || !inAir.isOn() && !p.onGround()) {
            return;
        }
        e.setX(e.x() * multiplier.value());
        e.setZ(e.z() * multiplier.value());
    }

    @Override
    public String suffix() {
        return String.format(java.util.Locale.ROOT, "%.1fx", multiplier.value());
    }
}
