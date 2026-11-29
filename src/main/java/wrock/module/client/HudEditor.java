package wrock.module.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import wrock.core.WrockClient;
import wrock.module.Category;
import wrock.module.Module;
import wrock.ui.hud.HudEditorScreen;

/** Opens the HUD editor (also reachable from the ClickGUI's "Edit HUD" button). */
@Module.Info(name = "HUDEditor", description = "Drag, scale, show and configure HUD elements.",
        category = Category.CLIENT, cheat = false, toggleable = false)
public final class HudEditor extends Module {
    @Override
    protected void onActivate() {
        WrockClient.get().runNextTick(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null || mc.screen instanceof ChatScreen || mc.screen instanceof wrock.ui.clickgui.ClickGuiScreen) {
                mc.setScreen(new HudEditorScreen(WrockClient.get().hud()));
            }
        });
    }
}
