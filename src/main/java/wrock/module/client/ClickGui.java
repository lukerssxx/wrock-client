package wrock.module.client;

import net.minecraft.client.Minecraft;
import wrock.core.WrockClient;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.EnumSetting;
import wrock.setting.NumberSetting;
import wrock.ui.Theme;
import wrock.ui.clickgui.ClickGuiScreen;

/**
 * Opens the ClickGUI. Its settings are the theme editor: accent colors, rounding, background
 * opacity, blur and font. They apply live to the GUI, HUD and menus. Bound to Right Shift by
 * default (the one module with a default key, per spec).
 */
@Module.Info(name = "ClickGUI", description = "Opens the module GUI. Its settings are the theme.",
        category = Category.CLIENT, cheat = false, toggleable = false, key = 344)
public final class ClickGui extends Module {
    public enum FontChoice { INTER, VANILLA }

    private final ColorSetting accent = add(new ColorSetting("Accent", "Main accent color", 0xFF8B5CF6, false));
    private final ColorSetting accent2 = add(new ColorSetting("Accent 2", "Secondary accent (gradients, highlights)", 0xFF22D3EE, false));
    private final NumberSetting rounding = add(new NumberSetting("Rounding", "Corner radius", 4, 0, 8, 0.5));
    private final NumberSetting opacity = add(new NumberSetting("Opacity", "Panel background opacity", 0.9, 0.3, 1.0, 0.05));
    private final BoolSetting blur = add(new BoolSetting("Blur", "Blur the world behind the GUI", true));
    private final EnumSetting<FontChoice> font = add(new EnumSetting<>("Font", "Inter (TTF) or the vanilla font", FontChoice.INTER));

    public ClickGui() {
        accent.onChange((o, n) -> apply());
        accent2.onChange((o, n) -> apply());
        rounding.onChange((o, n) -> apply());
        opacity.onChange((o, n) -> apply());
        blur.onChange((o, n) -> apply());
        font.onChange((o, n) -> apply());
        apply();
    }

    private void apply() {
        Theme t = Theme.INSTANCE;
        t.setAccent(accent.argb());
        t.setAccent2(accent2.argb());
        t.setRounding(rounding.floatValue());
        t.setBackgroundAlpha(opacity.floatValue());
        t.setBlur(blur.isOn());
        t.setCustomFont(font.is(FontChoice.INTER));
    }

    @Override
    protected void onActivate() {
        Minecraft mc = Minecraft.getInstance();
        // Next tick: when run from a chat command the chat screen is still open and closes
        // right after the command returns (Minecraft.execute would run immediately here).
        WrockClient.get().runNextTick(() -> {
            if (mc.screen == null || mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen) {
                mc.setScreen(new ClickGuiScreen(WrockClient.get().modules(), WrockClient.get().guiState(), keybind().key()));
            }
        });
    }
}
