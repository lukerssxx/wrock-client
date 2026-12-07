package wrock.module.player;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import wrock.core.MinecraftEnvironment;
import wrock.core.WrockClient;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;

/**
 * Remembers where you died: a chat line with the coordinates and a "Death" waypoint (shown by
 * WaypointESP), replaced at each death. Uses the position at the moment health reaches zero.
 */
@Module.Info(name = "DeathWaypoint", description = "Saves a waypoint and posts your coordinates when you die.",
        category = Category.PLAYER, cheat = false)
public final class DeathWaypoint extends Module {
    static final String NAME = "Death";

    private final BoolSetting waypoint = add(new BoolSetting("Waypoint", "Save a \"Death\" waypoint", true));
    private final BoolSetting chat = add(new BoolSetting("Chat message", "Post the coordinates in chat", true));
    private boolean recorded;

    @Override
    protected void onTick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        if (!p.isDeadOrDying()) {
            recorded = false;
            return;
        }
        if (recorded) {
            return;
        }
        recorded = true;
        int x = p.getBlockX(), y = p.getBlockY(), z = p.getBlockZ();
        MinecraftEnvironment env = new MinecraftEnvironment(WrockClient.get().gate());
        String dim = env.dimension();
        if (waypoint.isOn() && env.worldKey() != null) {
            WrockClient.get().waypoints().remove(env.worldKey(), NAME);
            WrockClient.get().waypoints().add(NAME, env.worldKey(), dim, x, y, z);
        }
        if (chat.isOn()) {
            p.displayClientMessage(Component.literal("You died at " + x + " " + y + " " + z
                    + (dim == null ? "" : " (" + dim.replace("minecraft:", "") + ")")
                    + (waypoint.isOn() ? ". Waypoint \"" + NAME + "\" saved." : "")).withStyle(ChatFormatting.GRAY), false);
        }
    }
}
