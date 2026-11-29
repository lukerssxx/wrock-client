package wrock.module.render;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Animation;
import wrock.setting.BoolSetting;
import wrock.setting.EnumSetting;
import wrock.setting.NumberSetting;
import wrock.util.Easing;

/**
 * Optifine-style zoom: the final FOV is divided by the zoom factor ({@code GameRendererMixin}),
 * eased in and out. While zoomed, the mouse wheel changes the factor instead of the hotbar, and
 * mouse sensitivity is scaled down by the factor so aiming stays controllable
 * ({@code MouseHandlerMixin}). "Hold" mode zooms only while the bound key is held.
 */
@Module.Info(name = "Zoom", description = "Zoom in (scroll to adjust).", category = Category.RENDER, cheat = false)
public final class Zoom extends Module {
    public enum Mode { TOGGLE, HOLD }

    private final EnumSetting<Mode> mode = add(new EnumSetting<>("Mode", "Toggle with the key, or zoom only while held", Mode.HOLD));
    private final NumberSetting factor = add(new NumberSetting("Factor", "How much to zoom", 4, 1.5, 50, 0.5));
    private final BoolSetting smooth = add(new BoolSetting("Smooth", "Ease the FOV change", true));
    private final BoolSetting scroll = add(new BoolSetting("Scroll adjust", "Mouse wheel changes the factor while zoomed", true));
    private final BoolSetting slowMouse = add(new BoolSetting("Scale sensitivity", "Slower mouse while zoomed", true));
    private final Animation anim = Animation.eased(1, 180, Easing.EASE_OUT_CUBIC);
    private double live = 4;

    @Override
    protected void onEnable() {
        live = factor.value();
    }

    @Override
    protected void onTick() {
        if (mode.is(Mode.HOLD) && keybind().isBound()) {
            var window = Minecraft.getInstance().getWindow();
            if (!InputConstants.isKeyDown(window, keybind().key())) {
                setEnabled(false);
            }
        }
    }

    /** @return multiplier for the FOV this frame (1 = no zoom) */
    public float fovFactor() {
        double target = isEnabled() ? 1.0 / live : 1.0;
        if (!smooth.isOn()) {
            anim.snap(target);
            return (float) target;
        }
        return (float) anim.set(target).get();
    }

    /** @return mouse sensitivity multiplier while zoomed */
    public double sensitivityFactor() {
        return isEnabled() && slowMouse.isOn() ? Math.max(0.05, 1.0 / Math.sqrt(live)) : 1.0;
    }

    /** @return true if the scroll was used to change the zoom */
    public boolean onScroll(double amount) {
        if (!isEnabled() || !scroll.isOn() || amount == 0) {
            return false;
        }
        live = Math.max(factor.min(), Math.min(factor.max(), live * (amount > 0 ? 1.15 : 1 / 1.15)));
        return true;
    }

    @Override
    public String suffix() {
        return String.format(java.util.Locale.ROOT, "%.1fx", live);
    }
}
