package wrock.command;

import wrock.config.ConfigManager;
import wrock.config.WhitelistEditor;
import wrock.core.social.FriendManager;
import wrock.core.social.MacroManager;
import wrock.core.social.WaypointManager;
import wrock.module.ModuleManager;

/** Everything the commands operate on. */
public record CommandServices(ModuleManager modules, ConfigManager config, FriendManager friends,
                              MacroManager macros, WaypointManager waypoints, WhitelistEditor whitelist,
                              Environment env, Runnable panic) {
}
