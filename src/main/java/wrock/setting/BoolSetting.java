package wrock.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** On/off setting. */
public final class BoolSetting extends Setting<Boolean> {
    public BoolSetting(String name, String description, boolean defaultValue) {
        super(name, description, defaultValue);
        init();
    }

    /** @return the current value as a primitive */
    public boolean isOn() { return get(); }

    /** Flips the value. */
    public void toggle() { set(!get()); }

    @Override public java.util.List<String> suggestions() { return java.util.List.of("true", "false", "toggle"); }

    @Override protected Boolean sanitize(Boolean candidate) { return candidate; }

    @Override public JsonElement toJson() { return new JsonPrimitive(get()); }

    @Override
    protected Boolean parse(JsonElement json) {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isBoolean()) {
            return null;
        }
        return json.getAsBoolean();
    }

    @Override
    public boolean parseAndSet(String text) {
        String t = text.trim().toLowerCase(java.util.Locale.ROOT);
        switch (t) {
            case "true", "on", "yes", "1" -> set(true);
            case "false", "off", "no", "0" -> set(false);
            case "toggle" -> toggle();
            default -> {
                return false;
            }
        }
        return true;
    }
}
