package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec2;
import wrock.event.Subscribe;
import wrock.event.events.MoveEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

/**
 * Lets you fly in survival. Every player move is replaced by one built from your keys: WASD
 * relative to where you look, jump to rise, sneak to sink, and nothing pressed means you hover.
 * Gravity and momentum are ignored while it's on. Fall distance is reset every tick so landing
 * doesn't hurt.
 */
@Module.Info(name = "Flight", description = "Fly in survival: WASD to move, jump to rise, sneak to sink.", category = Category.MOVEMENT)
public final class Flight extends Module {
    private final NumberSetting speed = add(new NumberSetting("Speed", "Horizontal blocks per tick", 1.0, 0.1, 5.0, 0.1));
    private final NumberSetting vertical = add(new NumberSetting("Vertical", "Up/down blocks per tick", 0.6, 0.1, 3.0, 0.1));

    @Subscribe
    private void onMove(MoveEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || e.type() != MoverType.SELF || p.isPassenger()) {
            return;
        }
        Vec2 in = p.input.getMoveVector();
        double[] xz = MoveMath.direction(in.x, in.y, p.getYRot(), speed.value());
        double y = MoveMath.vertical(p.input.keyPresses.jump(), p.input.keyPresses.shift(), vertical.value());
        e.setX(xz[0]);
        e.setY(y);
        e.setZ(xz[1]);
        p.setDeltaMovement(0, 0, 0);
        p.resetFallDistance();
    }

    @Override
    protected void onDisable() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            p.setDeltaMovement(0, 0, 0);
            p.resetFallDistance();
        }
    }
}
