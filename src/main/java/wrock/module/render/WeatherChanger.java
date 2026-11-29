package wrock.module.render;

import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.EnumSetting;

/** Client-side weather: rain and thunder levels for the client level ({@code LevelTimeWeatherMixin}). */
@Module.Info(name = "WeatherChanger", description = "Client-side clear/rain/thunder.", category = Category.RENDER, cheat = false)
public final class WeatherChanger extends Module {
    public enum Weather { CLEAR, RAIN, THUNDER }

    private final EnumSetting<Weather> weather = add(new EnumSetting<>("Weather", "", Weather.CLEAR));

    /** @return rain level override, or NaN when off */
    public float rain() {
        return isEnabled() ? (weather.is(Weather.CLEAR) ? 0f : 1f) : Float.NaN;
    }

    /** @return thunder level override, or NaN when off */
    public float thunder() {
        return isEnabled() ? (weather.is(Weather.THUNDER) ? 1f : 0f) : Float.NaN;
    }

    @Override
    public String suffix() { return weather.displayValue(); }
}
