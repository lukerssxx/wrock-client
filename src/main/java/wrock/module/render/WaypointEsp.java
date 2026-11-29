package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import wrock.core.MinecraftEnvironment;
import wrock.core.WrockClient;
import wrock.core.social.Waypoint;
import wrock.event.Subscribe;
import wrock.event.events.WorldOverlay2DEvent;
import wrock.event.events.Render3DEvent;
import wrock.event.events.TickEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Projection;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.ui.Theme;

import java.util.List;
import java.util.Locale;

/**
 * Shows this world's waypoints (current dimension): a beam and box at each, plus a projected label
 * with name and distance that stays readable at any range.
 */
@Module.Info(name = "WaypointESP", description = "Shows your waypoints with beams and labels.", category = Category.RENDER, cheat = false)
public final class WaypointEsp extends Module {
    private final BoolSetting beam = add(new BoolSetting("Beam", "Vertical beam", true));
    private final BoolSetting labels = add(new BoolSetting("Labels", "", true));
    private List<Waypoint> current = List.of();
    private final float[] p = new float[3];

    @Subscribe
    private void onTick(TickEvent.Post e) {
        MinecraftEnvironment env = new MinecraftEnvironment(WrockClient.get().gate());
        String world = env.worldKey();
        if (world == null) {
            current = List.of();
            return;
        }
        String dim = env.dimension();
        current = WrockClient.get().waypoints().forWorld(world).stream().filter(w -> w.dimension().equals(dim) && w.visible()).toList();
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (Waypoint w : current) {
            double x = w.x(), y = w.y(), z = w.z();
            if (beam.isOn() && Projection.visible(x, level.getMinY(), z, x + 1, level.getMaxY(), z + 1)) {
                e.renderer().line(x + 0.5, level.getMinY(), z + 0.5, x + 0.5, level.getMaxY(), z + 0.5, Renderer2D.fade(w.color(), 0.6f), true);
            }
            if (Projection.visible(x, y, z, x + 1, y + 1, z + 1)) {
                e.renderer().filledBox(x, y, z, x + 1, y + 1, z + 1, Renderer2D.alpha(w.color(), 50), true);
                e.renderer().box(x, y, z, x + 1, y + 1, z + 1, w.color(), true);
            }
        }
    }

    @Subscribe
    private void on2D(WorldOverlay2DEvent e) {
        LocalPlayer pl = Minecraft.getInstance().player;
        if (!labels.isOn() || pl == null || Minecraft.getInstance().options.hideGui) {
            return;
        }
        GuiGraphics g = e.graphics();
        Theme th = Theme.INSTANCE;
        for (Waypoint w : current) {
            if (!Projection.toScreen(w.x() + 0.5, w.y() + 1.5, w.z() + 0.5, g.guiWidth(), g.guiHeight(), p)) {
                continue;
            }
            double d = Math.sqrt(pl.distanceToSqr(w.x() + 0.5, w.y() + 0.5, w.z() + 0.5));
            String text = w.name() + String.format(Locale.ROOT, "  %.0fm", d);
            float tw = th.font().width(text) + 10;
            Renderer2D.roundedRect(g, p[0] - tw / 2, p[1] - 12, tw, 12, 3, 0xB0101014);
            Renderer2D.rect(g, p[0] - tw / 2 + 2, p[1] - 1.5f, tw - 4, 1, w.color());
            th.font().draw(g, text, p[0] - tw / 2 + 5, p[1] - 10, Theme.TEXT, false);
        }
    }
}
