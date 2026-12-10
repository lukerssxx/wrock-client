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
            wrock.module.render.BlockSelection.class,
            wrock.module.render.BreakIndicators.class,
            // movement
            Sprint.class,
            wrock.module.movement.AutoWalk.class,
            wrock.module.movement.Flight.class,
            wrock.module.movement.Speed.class,
            wrock.module.movement.NoFall.class,
            wrock.module.movement.Step.class,
            wrock.module.movement.Jesus.class,
            wrock.module.movement.Spider.class,
            wrock.module.movement.SafeWalk.class,
            wrock.module.movement.Parkour.class,
            wrock.module.movement.NoJumpDelay.class,
            // player (DeathWaypoint before AutoRespawn: record the spot, then respawn)
            wrock.module.player.DeathWaypoint.class,
            wrock.module.player.AutoRespawn.class,
            wrock.module.player.AutoEat.class,
            wrock.module.player.AutoTool.class,
            wrock.module.player.AutoReplenish.class,
            wrock.module.player.AntiAFK.class,
            wrock.module.player.FastUse.class,
            wrock.module.player.FastBreak.class,
            // world
            wrock.module.world.AutoFish.class,
            // misc
            wrock.module.misc.AutoReconnect.class,
            wrock.module.misc.BetterChat.class,
            // performance
            wrock.module.perf.Performance.class,
            wrock.module.perf.EntityCap.class
    );

    private Modules() {
    }
}
