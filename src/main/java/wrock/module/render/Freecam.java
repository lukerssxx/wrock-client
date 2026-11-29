package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

/**
 * Detaches the camera and flies it freely while your player stays put.
 * <ul>
 *   <li>{@code CameraMixin}: after {@code Camera.setup}, the camera position/rotation come from
 *   here (interpolated per frame) and the camera is "detached", so your own player renders.</li>
 *   <li>{@code KeyboardInputMixin}: movement keys drive the camera and the player gets no input.</li>
 *   <li>{@code EntityTurnMixin}: mouse movement turns the camera, not the player.</li>
 * </ul>
 * Purely client-side. The server keeps seeing your player standing still.
 */
@Module.Info(name = "Freecam", description = "Fly the camera around while your player stays still.", category = Category.RENDER)
public final class Freecam extends Module {
    private final NumberSetting speed = add(new NumberSetting("Speed", "Blocks per tick", 1.0, 0.1, 5, 0.1));
    private double x, y, z, px, py, pz;
    private float yaw, pitch;
    private Input input = Input.EMPTY;

    @Override
    protected void onEnable() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            setEnabled(false);
            return;
        }
        x = px = p.getX();
        y = py = p.getEyeY();
        z = pz = p.getZ();
        yaw = p.getYRot();
        pitch = p.getXRot();
        input = Input.EMPTY;
    }

    /** Called by KeyboardInputMixin each tick with the keys the player is holding. */
    public void setInput(Input keys) {
        this.input = keys;
    }

    @Override
    protected void onTick() {
        px = x;
        py = y;
        pz = z;
        double s = speed.value() * (input.sprint() ? 2 : 1);
        double rad = Math.toRadians(yaw);
        double fx = -Math.sin(rad), fz = Math.cos(rad);
        double rx = -fz, rz = fx;
        double f = (input.forward() ? 1 : 0) - (input.backward() ? 1 : 0);
        double sideways = (input.right() ? 1 : 0) - (input.left() ? 1 : 0);
        double up = (input.jump() ? 1 : 0) - (input.shift() ? 1 : 0);
        double mx = fx * f + rx * sideways;
        double mz = fz * f + rz * sideways;
        double len = Math.sqrt(mx * mx + mz * mz + up * up);
        if (len > 1e-6) {
            x += mx / len * s;
            y += up / len * s;
            z += mz / len * s;
        }
    }

    /** Mouse turn (same scale as {@code Entity.turn}). */
    public void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
    }

    public double x(float pt) { return px + (x - px) * pt; }
    public double y(float pt) { return py + (y - py) * pt; }
    public double z(float pt) { return pz + (z - pz) * pt; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
}
