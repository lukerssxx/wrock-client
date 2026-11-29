package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.event.events.TickEvent;
import wrock.event.events.WorldChangeEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Renderer2D;
import wrock.setting.ColorSetting;
import wrock.setting.NumberSetting;

/**
 * A trail of where you've walked. Positions go into a fixed ring buffer (no allocation after
 * enable) whenever you've moved a quarter block; older segments fade out. Cleared on world change.
 */
@Module.Info(name = "Breadcrumbs", description = "Draws a fading trail of your path.", category = Category.RENDER, cheat = false)
public final class Breadcrumbs extends Module {
    private final NumberSetting length = add(new NumberSetting("Length", "Points kept", 1000, 50, 5000, 50));
    private final ColorSetting color = add(new ColorSetting("Color", "", 0xFF8B5CF6, true));
    private double[] ring = new double[0];
    private int head;
    private int size;

    @Override
    protected void onEnable() {
        ring = new double[length.intValue() * 3];
        head = 0;
        size = 0;
    }

    @Subscribe
    private void onWorld(WorldChangeEvent e) {
        size = 0;
    }

    @Subscribe
    private void onTick(TickEvent.Post e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || ring.length == 0) {
            return;
        }
        double x = p.getX(), y = p.getY() + 0.1, z = p.getZ();
        if (size > 0) {
            int last = ((head - 1 + capacity()) % capacity()) * 3;
            double dx = x - ring[last], dy = y - ring[last + 1], dz = z - ring[last + 2];
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 < 0.0625) {
                return;
            }
            if (d2 > MAX_STEP * MAX_STEP) {
                push(Double.NaN, Double.NaN, Double.NaN); // teleport, pearl, respawn: break the line
            }
        }
        push(x, y, z);
    }

    /** Longest per-tick move still drawn as a connected trail (elytra and falling stay under it). */
    static final double MAX_STEP = 10;

    private void push(double x, double y, double z) {
        int i = head * 3;
        ring[i] = x;
        ring[i + 1] = y;
        ring[i + 2] = z;
        head = (head + 1) % capacity();
        size = Math.min(size + 1, capacity());
    }

    private int capacity() {
        return ring.length / 3;
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        if (size < 2) {
            return;
        }
        int cap = capacity();
        int start = (head - size + cap) % cap;
        for (int k = 0; k < size - 1; k++) {
            int a = ((start + k) % cap) * 3;
            int b = ((start + k + 1) % cap) * 3;
            if (Double.isNaN(ring[a]) || Double.isNaN(ring[b])) {
                continue;
            }
            float age = (float) k / size;
            e.renderer().line(ring[a], ring[a + 1], ring[a + 2], ring[b], ring[b + 1], ring[b + 2],
                    Renderer2D.fade(color.argb(), 0.15f + 0.85f * age), false);
        }
    }
}
