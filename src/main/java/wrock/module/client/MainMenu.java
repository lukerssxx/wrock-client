package wrock.module.client;

import wrock.module.Category;
import wrock.module.Module;

/**
 * Replaces the vanilla title screen with Wrock's (logo, buttons, changelog, companion mods).
 * Turn off to keep the vanilla menu. The hook is {@code MinecraftMixin} on {@code setScreen}.
 */
@Module.Info(name = "MainMenu", description = "Wrock's main menu instead of the vanilla title screen.",
        category = Category.CLIENT, cheat = false, hidden = true, defaultEnabled = true)
public final class MainMenu extends Module {
}
