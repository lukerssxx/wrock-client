package wrock.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.NumberSetting;

import java.util.Random;

/**
 * Does something small every so often (jump, turn, swing, crouch) so you don't count as idle.
 * By default it only acts after you've been idle for the whole interval; its own movements
 * don't count as you being active.
 */
@Module.Info(name = "AntiAFK", description = "Jumps, turns or swings now and then so you aren't marked idle.", category = Category.PLAYER)
public final class AntiAFK extends Module {
    private final NumberSetting interval = add(new NumberSetting("Interval", "Seconds between actions", 30, 5, 300, 5));
    private final BoolSetting onlyIdle = add(new BoolSetting("Only when idle", "Wait until you haven't moved for the interval", true));
    private final BoolSetting jump = add(new BoolSetting("Jump", "", true));
    private final BoolSetting turn = add(new BoolSetting("Turn", "Look a little to the side", true));
    private final BoolSetting swing = add(new BoolSetting("Swing", "Swing your arm", true));
    private final BoolSetting crouch = add(new BoolSetting("Crouch", "Crouch for a moment", false));
    private final Random random = new Random();
    private int idleTicks;
    private int crouchTicks;
    private double lastX, lastY, lastZ;
    private float lastYaw, lastPitch;

    @Override
    protected void onEnable() {
        idleTicks = 0;
        remember(Minecraft.getInstance().player);
    }

    @Override
    protected void onDisable() {
        if (crouchTicks > 0) {
            Minecraft.getInstance().options.keyShift.setDown(false);
            crouchTicks = 0;
        }
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) {
            return;
        }
        if (crouchTicks > 0 && --crouchTicks == 0) {
            mc.options.keyShift.setDown(false);
        }
        boolean moved = p.getX() != lastX || p.getY() != lastY || p.getZ() != lastZ
                || p.getYRot() != lastYaw || p.getXRot() != lastPitch;
        remember(p);
        idleTicks = moved && onlyIdle.isOn() ? 0 : idleTicks + 1;
        if (idleTicks < interval.intValue() * 20) {
            return;
        }
        idleTicks = 0;
        if (jump.isOn() && p.onGround()) {
            p.jumpFromGround();
        }
        if (turn.isOn()) {
            p.setYRot(p.getYRot() + (random.nextBoolean() ? 1 : -1) * (15 + random.nextInt(30)));
        }
        if (swing.isOn()) {
            p.swing(InteractionHand.MAIN_HAND);
        }
        if (crouch.isOn() && mc.screen == null) {
            mc.options.keyShift.setDown(true);
            crouchTicks = 6;
        }
        remember(p); // our own action isn't "you moving"
    }

    private void remember(LocalPlayer p) {
        if (p != null) {
            lastX = p.getX();
            lastY = p.getY();
            lastZ = p.getZ();
            lastYaw = p.getYRot();
            lastPitch = p.getXRot();
        }
    }
}
