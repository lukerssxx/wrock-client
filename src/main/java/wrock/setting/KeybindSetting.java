package wrock.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * A GLFW key code, or {@link #UNBOUND}. Serialized as the integer code so it survives
 * keyboard-layout changes.
 */
public final class KeybindSetting extends Setting<Integer> {
    /** GLFW_KEY_UNKNOWN. */
    public static final int UNBOUND = -1;
    /** GLFW_KEY_LAST. */
    private static final int MAX_KEY = 348;

    public KeybindSetting(String name, String description, int defaultKey) {
        super(name, description, defaultKey);
        init();
    }

    public int key() { return get(); }
    public boolean isBound() { return get() != UNBOUND; }
    public void unbind() { set(UNBOUND); }

    @Override
    protected Integer sanitize(Integer candidate) {
        return candidate >= 0 && candidate <= MAX_KEY ? candidate : UNBOUND;
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(get()); }

    @Override
    protected Integer parse(JsonElement json) {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber()) {
            return null;
        }
        return json.getAsInt();
    }

    /** Accepts a key name (via {@link KeyNames}) or a raw code. */
    @Override
    public boolean parseAndSet(String text) {
        int code = KeyNames.parse(text);
        if (code == Integer.MIN_VALUE) {
            return false;
        }
        set(code);
        return true;
    }

    @Override public String displayValue() { return KeyNames.name(get()); }

    @Override public java.util.List<String> suggestions() { return KeyNames.common(); }
}
