package wrock.module.movement;

import net.minecraft.client.Minecraft;
import wrock.module.Category;
import wrock.module.Module;

/**
 * Holds the forward key for you (same key binding vanilla reads), for long trips. Pressing and
 * releasing forward yourself doesn't stop it; turn the module off to stop.
 */
@Module.Info(name = "AutoWalk", description = "Keeps walking forward.", category = Category.MOVEMENT, cheat = false)
public final class AutoWalk extends Module {
    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) {
            mc.options.keyUp.setDown(true);
        }
    }

    @Override
    protected void onDisable() {
        Minecraft.getInstance().options.keyUp.setDown(false);
    }
}
