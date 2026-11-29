package wrock.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Free text with a length cap. Control characters are stripped. */
public final class StringSetting extends Setting<String> {
    private final int maxLength;

    public StringSetting(String name, String description, String defaultValue, int maxLength) {
        super(name, description, defaultValue);
        if (maxLength <= 0) {
            throw new IllegalArgumentException(name + ": maxLength must be > 0");
        }
        this.maxLength = maxLength;
        init();
    }

    public int maxLength() { return maxLength; }

    @Override
    protected String sanitize(String candidate) {
        StringBuilder sb = new StringBuilder(Math.min(candidate.length(), maxLength));
        for (int i = 0; i < candidate.length() && sb.length() < maxLength; i++) {
            char c = candidate.charAt(i);
            if (c >= 0x20 && c != 0x7F) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(get()); }

    @Override
    protected String parse(JsonElement json) {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isString()) {
            return null;
        }
        return json.getAsString();
    }

    @Override
    public boolean parseAndSet(String text) {
        set(text);
        return true;
    }
}
