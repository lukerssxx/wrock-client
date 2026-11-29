package wrock.module.client;

import net.minecraft.client.Minecraft;
import wrock.core.WrockClient;
import wrock.event.Priority;
import wrock.event.Subscribe;
import wrock.event.events.Render2DEvent;
import wrock.event.events.TickEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;

/**
 * Master switch for the HUD. Each element (watermark, module list, info, coords, armor, potions,
 * keybinds, notifications, radar, minimap, target info, combo) is placed, scaled, shown and
 * configured in the HUD editor ({@code HUDEditor} module, or the button in the ClickGUI).
 */
@Module.Info(name = "HUD", description = "Shows the Wrock HUD. Edit the layout with HUDEditor.",
        category = Category.CLIENT, cheat = false, hidden = true, defaultEnabled = true)
public final class Hud extends Module {
    private final BoolSetting hideInF3 = add(new BoolSetting("Hide in F3", "Hide the HUD while the debug screen is open", true));

    @Subscribe
    private void onTick(TickEvent.Post e) {
        if (Minecraft.getInstance().player != null) {
            WrockClient.get().hud().tick();
        }
    }

    /** Lowest priority: drawn after world-anchored 2D overlays (nametags, health bars, labels), so panels stay on top. */
    @Subscribe(priority = Priority.LOWEST)
    private void onRender(Render2DEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || (hideInF3.isOn() && mc.getDebugOverlay().showDebugScreen())
                || mc.screen instanceof wrock.ui.hud.HudEditorScreen) {
            return;
        }
        WrockClient.get().hud().render(event.graphics(), event.partialTick(), event.graphics().guiWidth(), event.graphics().guiHeight());
    }
}
