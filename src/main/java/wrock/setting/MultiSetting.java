package wrock.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Any-of-N setting over a fixed list of option names (e.g. ESP targets: Players, Mobs,
 * Animals). The value is an unmodifiable set that keeps the declared option order.
 * Unknown names are dropped on load.
 */
public final class MultiSetting extends Setting<Set<String>> {
    private final List<String> options;

    public MultiSetting(String name, String description, List<String> options, Set<String> defaults) {
        super(name, description, Set.copyOf(defaults));
        if (options.isEmpty()) {
            throw new IllegalArgumentException(name + ": needs at least one option");
        }
        this.options = List.copyOf(options);
        init();
    }

    /** @return every selectable option, in display order */
    public List<String> options() { return options; }

    /** @return whether {@code option} is selected (case-insensitive) */
    public boolean isSelected(String option) {
        for (String s : get()) {
            if (s.equalsIgnoreCase(option)) {
                return true;
            }
        }
        return false;
    }

    /** Selects or clears one option. */
    public void setSelected(String option, boolean selected) {
        Set<String> next = new LinkedHashSet<>(get());
        String canonical = canonical(option);
        if (canonical == null) {
            return;
        }
        if (selected) {
            next.add(canonical);
        } else {
            next.remove(canonical);
        }
        set(next);
    }

    /** Flips one option. */
    public void toggle(String option) { setSelected(option, !isSelected(option)); }

    @Override
    protected Set<String> sanitize(Set<String> candidate) {
        Set<String> wanted = new LinkedHashSet<>();
        for (String s : candidate) {
            String c = canonical(s);
            if (c != null) {
                wanted.add(c);
            }
        }
        // Rebuild in declared order so equals()/display are stable.
        Set<String> ordered = new LinkedHashSet<>();
        for (String o : options) {
            if (wanted.contains(o)) {
                ordered.add(o);
            }
        }
        return Collections.unmodifiableSet(ordered);
    }

    @Override
    public JsonElement toJson() {
        JsonArray arr = new JsonArray();
        for (String s : get()) {
            arr.add(s);
        }
        return arr;
    }

    @Override
    protected Set<String> parse(JsonElement json) {
        if (!json.isJsonArray()) {
            return null;
        }
        Set<String> out = new LinkedHashSet<>();
        for (JsonElement e : json.getAsJsonArray()) {
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
                out.add(e.getAsString());
            }
        }
        return out;
    }

    /** Accepts {@code a,b,c}, {@code none}, or {@code all}. */
    @Override
    public boolean parseAndSet(String text) {
        String t = text.trim();
        if (t.equalsIgnoreCase("none")) {
            set(Set.of());
            return true;
        }
        if (t.equalsIgnoreCase("all")) {
            set(new LinkedHashSet<>(options));
            return true;
        }
        List<String> picked = new ArrayList<>();
        for (String part : t.split(",")) {
            String c = canonical(part.trim());
            if (c == null) {
                return false;
            }
            picked.add(c);
        }
        set(new LinkedHashSet<>(picked));
        return true;
    }

    @Override
    public java.util.List<String> suggestions() {
        java.util.List<String> out = new java.util.ArrayList<>(options);
        out.add("all");
        out.add("none");
        return out;
    }

    @Override
    public String displayValue() { return get().isEmpty() ? "None" : String.join(", ", get()); }

    private String canonical(String s) {
        if (s == null) {
            return null;
        }
        for (String o : options == null ? List.<String>of() : options) {
            if (o.equalsIgnoreCase(s.trim())) {
                return o;
            }
        }
        return null;
    }

    @Override
    public String toString() { return name().toLowerCase(Locale.ROOT) + "=" + displayValue(); }
}
