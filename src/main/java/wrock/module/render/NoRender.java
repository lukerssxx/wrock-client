package wrock.module.render;

import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;

/**
 * Hides distracting effects. Each option is a separate hook:
 * <ul>
 *   <li>Hurt camera: {@code GameRenderer.bobHurt} (GameRendererMixin)</li>
 *   <li>Fire / water / in-wall overlays: {@code ScreenEffectRenderer} (ScreenEffectRendererMixin)</li>
 *   <li>Camera overlays (pumpkin, vignette, portal, spyglass), boss bars, scoreboard: wrapped
 *   vanilla HUD elements via Fabric's {@code HudElementRegistry.replaceElement}</li>
 *   <li>Totem animation: {@code GameRenderer.displayItemActivation} (GameRendererMixin)</li>
 * </ul>
 * Not a cheat: hides only what you see.
 */
@Module.Info(name = "NoRender", description = "Hide hurt cam, fire/water overlays, pumpkin, boss bar and more.",
        category = Category.RENDER, cheat = false)
public final class NoRender extends Module {
    private final BoolSetting hurtCam = add(new BoolSetting("Hurt camera", "No screen shake when hit", true));
    private final BoolSetting fire = add(new BoolSetting("Fire overlay", "", true));
    private final BoolSetting water = add(new BoolSetting("Water overlay", "", true));
    private final BoolSetting inWall = add(new BoolSetting("In-wall overlay", "Block texture when your head is inside a block", true));
    private final BoolSetting overlays = add(new BoolSetting("Camera overlays", "Pumpkin, vignette, portal, spyglass", true));
    private final BoolSetting bossBar = add(new BoolSetting("Boss bar", "", false));
    private final BoolSetting scoreboard = add(new BoolSetting("Scoreboard", "", false));
    private final BoolSetting totem = add(new BoolSetting("Totem animation", "", true));

    public boolean hurtCam() { return isEnabled() && hurtCam.isOn(); }
    public boolean fire() { return isEnabled() && fire.isOn(); }
    public boolean water() { return isEnabled() && water.isOn(); }
    public boolean inWall() { return isEnabled() && inWall.isOn(); }
    public boolean overlays() { return isEnabled() && overlays.isOn(); }
    public boolean bossBar() { return isEnabled() && bossBar.isOn(); }
    public boolean scoreboard() { return isEnabled() && scoreboard.isOn(); }
    public boolean totem() { return isEnabled() && totem.isOn(); }
}
