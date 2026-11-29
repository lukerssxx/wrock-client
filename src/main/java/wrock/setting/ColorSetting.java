package wrock.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Locale;

/**
 * ARGB color stored as an int. Serialized as {@code "#AARRGGBB"}. Accepts {@code #RRGGBB}
 * (opaque) and {@code #AARRGGBB} when parsing.
 */
public final class ColorSetting extends Setting<Integer> {
    private final boolean allowAlpha;

    /**
     * @param argb       default color, 0xAARRGGBB
     * @param allowAlpha if false, alpha is forced to 255
     */
    public ColorSetting(String name, String description, int argb, boolean allowAlpha) {
        super(name, description, argb);
        this.allowAlpha = allowAlpha;
        init();
    }

    public int argb() { return get(); }
    public int alpha() { return (get() >>> 24) & 0xFF; }
    public int red() { return (get() >> 16) & 0xFF; }
    public int green() { return (get() >> 8) & 0xFF; }
    public int blue() { return get() & 0xFF; }
    public boolean allowsAlpha() { return allowAlpha; }

    /** @return the color with its alpha replaced */
    public int withAlpha(int alpha) { return (get() & 0x00FFFFFF) | ((alpha & 0xFF) << 24); }

    @Override
    protected Integer sanitize(Integer candidate) {
        return allowAlpha ? candidate : (candidate | 0xFF000000);
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(format(get())); }

    @Override
    protected Integer parse(JsonElement json) {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isString()) {
            return null;
        }
        return parseHex(json.getAsString());
    }

    @Override
    public boolean parseAndSet(String text) {
        Integer c = parseHex(text);
        if (c == null) {
            return false;
        }
        set(c);
        return true;
    }

    @Override public String displayValue() { return format(get()); }

    /** @return {@code #AARRGGBB} */
    public static String format(int argb) {
        return String.format(Locale.ROOT, "#%08X", argb);
    }

    /** @return the parsed color, or null if {@code s} isn't {@code #RRGGBB} / {@code #AARRGGBB} */
    public static Integer parseHex(String s) {
        String t = s.trim();
        if (t.startsWith("#")) {
            t = t.substring(1);
        }
        if (t.length() != 6 && t.length() != 8) {
            return null;
        }
        try {
            long v = Long.parseLong(t, 16);
            return t.length() == 6 ? (int) (v | 0xFF000000L) : (int) v;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
