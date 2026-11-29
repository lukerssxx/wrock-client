package wrock.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Locale;

/** One-of-N setting backed by an enum. Serialized by constant name. */
public final class EnumSetting<E extends Enum<E>> extends Setting<E> {
    private final Class<E> type;
    private final E[] values;

    public EnumSetting(String name, String description, E defaultValue) {
        super(name, description, defaultValue);
        this.type = defaultValue.getDeclaringClass();
        this.values = type.getEnumConstants();
        init();
    }

    /** @return every constant, in declaration order */
    public E[] values() { return values.clone(); }

    /** Moves to the next constant (wrapping), or the previous one if {@code forward} is false. */
    public void cycle(boolean forward) {
        int n = values.length;
        int i = get().ordinal();
        set(values[(i + (forward ? 1 : n - 1)) % n]);
    }

    /** @return whether the current value is {@code e} */
    public boolean is(E e) { return get() == e; }

    @Override protected E sanitize(E candidate) { return candidate; }

    @Override public JsonElement toJson() { return new JsonPrimitive(get().name()); }

    @Override
    protected E parse(JsonElement json) {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isString()) {
            return null;
        }
        return byName(json.getAsString());
    }

    @Override
    public boolean parseAndSet(String text) {
        E e = byName(text.trim());
        if (e == null) {
            return false;
        }
        set(e);
        return true;
    }

    @Override
    public String displayValue() { return pretty(get()); }

    @Override
    public java.util.List<String> suggestions() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (E e : values) {
            out.add(e.name().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    /**
     * @return {@code SOME_MODE} as {@code Some Mode}, or the constant's own {@code toString()}
     *         when the enum overrides it (for names like "Max FPS")
     */
    public static String pretty(Enum<?> e) {
        String custom = e.toString();
        if (!custom.equals(e.name())) {
            return custom;
        }
        String[] parts = e.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    private E byName(String s) {
        String norm = s.replace(' ', '_').replace('-', '_');
        for (E e : values) {
            if (e.name().equalsIgnoreCase(norm)) {
                return e;
            }
        }
        return null;
    }
}
