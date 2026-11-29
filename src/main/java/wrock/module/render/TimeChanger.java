package wrock.module.render;

import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

/**
 * Client-side time of day ({@code LevelTimeWeatherMixin} overrides {@code Level.getDayTime()} for the
 * client level only). Sky, light and celestial timelines follow it; the server's time is untouched.
 */
@Module.Info(name = "TimeChanger", description = "Client-side time of day.", category = Category.RENDER, cheat = false)
public final class TimeChanger extends Module {
    private final NumberSetting time = add(new NumberSetting("Time", "Ticks: 0 sunrise, 6000 noon, 13000 night, 18000 midnight", 6000, 0, 23999, 100));

    /** @return the overridden day time, or -1 when off */
    public long dayTime() {
        return isEnabled() ? time.intValue() : -1;
    }

    @Override
    public String suffix() { return Integer.toString(time.intValue()); }
}
