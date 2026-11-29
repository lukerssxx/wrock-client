package wrock.module;

import wrock.module.client.ClickGui;
import wrock.module.client.Hud;
import wrock.module.client.HudEditor;
import wrock.module.client.MainMenu;
import wrock.module.client.Notifications;
import wrock.module.movement.Sprint;

import java.util.List;

/**
 * The explicit module list. {@link ModuleManager#registerAll} instantiates these in order.
 * Adding a module means adding its class here; nothing is discovered by scanning.
 */
public final class Modules {
    public static final List<Class<? extends Module>> ALL = List.of(
            // client
            ClickGui.class,
            Hud.class,
            HudEditor.class,
            MainMenu.class,
            Notifications.class,
            // render
            wrock.module.render.Esp.class,
            wrock.module.render.Tracers.class,
            wrock.module.render.Fullbright.class,
            wrock.module.render.Xray.class,
            wrock.module.render.Zoom.class,
            wrock.module.render.NoRender.class,
            wrock.module.render.Nametags.class,
            wrock.module.render.Chams.class,
            wrock.module.render.Skeleton.class,
            wrock.module.render.HealthBars.class,
            wrock.module.render.StorageEsp.class,
            wrock.module.render.BlockEsp.class,
            wrock.module.render.Search.class,
            wrock.module.render.LightEsp.class,
            wrock.module.render.BaseFinder.class,
            wrock.module.render.HoleEsp.class,
            wrock.module.render.WaypointEsp.class,
            wrock.module.render.Trajectories.class,
            wrock.module.render.Breadcrumbs.class,
            wrock.module.render.ChunkTrail.class,
            wrock.module.render.Freecam.class,
            wrock.module.render.TimeChanger.class,
            wrock.module.render.WeatherChanger.class,
            // movement
            Sprint.class,
            // performance
            wrock.module.perf.Performance.class
    );

    private Modules() {
    }
}
