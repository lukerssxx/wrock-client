package wrock.module.perf;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;
import wrock.core.WrockClient;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.EnumSetting;
import wrock.setting.NumberSetting;
import wrock.ui.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * One switch for frame rate: applies a preset to vanilla's video options (render, simulation and
 * entity distance, particles, clouds, entity shadows, menu blur) and to Wrock's own costs (GUI
 * blur, the box caps of BlockESP, Search and LightESP).
 *
 * <p>On disable every value it changed goes back to what it was, unless you changed that value
 * yourself in the meantime (then yours is kept). Switching presets while on applies the new one
 * immediately. Video options are changed through vanilla's {@code OptionInstance.set}, so the
 * game reacts exactly as if you'd moved the slider (chunks reload for render distance).</p>
 */
@Module.Info(name = "Performance", description = "Frame-rate presets for video options and Wrock's own render costs.",
        category = Category.PERF, cheat = false)
public final class Performance extends Module {
    public enum Preset {
        QUALITY(PerformancePreset.QUALITY), BALANCED(PerformancePreset.BALANCED), MAX_FPS(PerformancePreset.MAX_FPS);

        final PerformancePreset values;

        Preset(PerformancePreset values) {
            this.values = values;
        }

        @Override
        public String toString() {
            // Must not call EnumSetting.pretty here: pretty() calls toString().
            return this == MAX_FPS ? "Max FPS" : name().charAt(0) + name().substring(1).toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final String[] CAPPED_MODULES = {"BlockESP", "Search", "LightESP"};

    private final EnumSetting<Preset> preset = add(new EnumSetting<>("Preset", "Quality, Balanced or Max FPS", Preset.BALANCED));
    private final BoolSetting distances = add(new BoolSetting("View distances",
            "Change render, simulation and entity distance", true));
    private final BoolSetting effects = add(new BoolSetting("Effects", "Change particles, clouds, shadows and blur", true));
    private final BoolSetting espCaps = add(new BoolSetting("ESP caps", "Cap boxes drawn by BlockESP, Search and LightESP", true));

    /** What was there before we changed it, and what we set (to detect later edits by the user). */
    private record Change(Runnable restore, java.util.function.Supplier<Object> current, Object ours) {
    }

    private final List<Change> changes = new ArrayList<>();

    public Performance() {
        preset.onChange((o, n) -> {
            if (isEnabled()) {
                restore();
                apply();
            }
        });
    }

    @Override
    protected void onEnable() {
        apply();
    }

    @Override
    protected void onDisable() {
        restore();
    }

    @Override
    public String suffix() {
        return preset.get().toString();
    }

    private void apply() {
        PerformancePreset p = preset.get().values;
        Options o = Minecraft.getInstance().options;
        if (distances.isOn()) {
            set(o.renderDistance(), p.renderDistance());
            set(o.simulationDistance(), p.simulationDistance());
            set(o.entityDistanceScaling(), p.entityDistance());
        }
        if (effects.isOn()) {
            set(o.particles(), ParticleStatus.values()[p.particles()]);
            set(o.cloudStatus(), switch (p.clouds()) {
                case 0 -> CloudStatus.OFF;
                case 1 -> CloudStatus.FAST;
                default -> CloudStatus.FANCY;
            });
            set(o.entityShadows(), p.entityShadows());
            set(o.menuBackgroundBlurriness(), p.menuBlur());
            Theme th = Theme.INSTANCE;
            boolean before = th.blur();
            th.setBlur(p.guiBlur());
            changes.add(new Change(() -> th.setBlur(before), th::blur, p.guiBlur()));
        }
        if (espCaps.isOn()) {
            for (String name : CAPPED_MODULES) {
                WrockClient.get().modules().byName(name).flatMap(m -> m.setting("Max rendered")).ifPresent(s -> {
                    if (s instanceof NumberSetting n) {
                        double before = n.value();
                        double ours = Math.max(n.min(), Math.min(n.max(), p.espCap()));
                        n.set(ours);
                        changes.add(new Change(() -> n.set(before), n::get, ours));
                    }
                });
            }
        }
        if (distances.isOn() || effects.isOn()) {
            Minecraft.getInstance().options.save();
        }
    }

    private <T> void set(OptionInstance<T> option, T value) {
        T before = option.get();
        option.set(value);
        T ours = option.get(); // what the option actually accepted
        changes.add(new Change(() -> option.set(before), option::get, ours));
    }

    private void restore() {
        boolean options = false;
        for (int i = changes.size() - 1; i >= 0; i--) {
            Change c = changes.get(i);
            // Keep a value the user changed after we set it.
            if (java.util.Objects.equals(c.current().get(), c.ours())) {
                c.restore().run();
                options = true;
            }
        }
        changes.clear();
        if (options && Minecraft.getInstance().options != null) {
            Minecraft.getInstance().options.save();
        }
    }

    /** For the settings screen and tests: the values a preset sets. */
    public static PerformancePreset values(Preset p) {
        return p.values;
    }
}
