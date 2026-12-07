package wrock.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

/**
 * Respawns automatically after a short delay, the same way the death screen's Respawn button
 * does ({@code LocalPlayer.respawn()}). Never in hardcore, where respawning means spectating.
 */
@Module.Info(name = "AutoRespawn", description = "Respawns for you when you die (never in hardcore).",
        category = Category.PLAYER, cheat = false)
public final class AutoRespawn extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay", "Ticks to wait on the death screen (20 = 1 s)", 10, 0, 100, 1));
    private int waited;

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof DeathScreen) || mc.player == null || mc.level == null
                || mc.level.getLevelData().isHardcore()) {
            waited = 0;
            return;
        }
        if (waited++ < delay.intValue()) {
            return;
        }
        waited = 0;
        mc.player.respawn();
        mc.setScreen(null);
    }
}
