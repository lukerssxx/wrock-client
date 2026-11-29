package wrock.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Base for registry-id lists ({@code minecraft:diamond_ore}). Ids are validated against
 * Minecraft's identifier grammar, normalized ({@code diamond_ore} becomes
 * {@code minecraft:diamond_ore}) and kept sorted. Ids that no registry knows are kept, so a
 * config written with a mod installed survives a launch without it.
 */
public abstract class IdListSetting extends Setting<Set<String>> {
    /** {@code namespace:path} per {@code net.minecraft.resources.Identifier}. */
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    protected IdListSetting(String name, String description, Set<String> defaults) {
        super(name, description, Set.copyOf(defaults));
        init();
    }

    /** @return whether {@code id} is in the list (normalized first) */
    public boolean containsId(String id) {
        String n = normalize(id);
        return n != null && get().contains(n);
    }

    /** Adds an id. @return false if the id is malformed */
    public boolean add(String id) {
        String n = normalize(id);
        if (n == null) {
            return false;
        }
        TreeSet<String> next = new TreeSet<>(get());
        next.add(n);
        set(next);
        return true;
    }

    /** Removes an id. */
    public void remove(String id) {
        String n = normalize(id);
        if (n == null) {
            return;
        }
        TreeSet<String> next = new TreeSet<>(get());
        next.remove(n);
        set(next);
    }

    /** @return {@code namespace:path}, or null if {@code raw} isn't a valid id */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim().toLowerCase(Locale.ROOT);
        if (!t.contains(":")) {
            t = "minecraft:" + t;
        }
        return ID.matcher(t).matches() ? t : null;
    }

    @Override
    protected Set<String> sanitize(Set<String> candidate) {
        TreeSet<String> out = new TreeSet<>();
        for (String s : candidate) {
            String n = normalize(s);
            if (n != null) {
                out.add(n);
            }
        }
        return Collections.unmodifiableSet(out);
    }

    @Override
    public JsonElement toJson() {
        JsonArray arr = new JsonArray();
        get().forEach(arr::add);
        return arr;
    }

    @Override
    protected Set<String> parse(JsonElement json) {
        if (!json.isJsonArray()) {
            return null;
        }
        TreeSet<String> out = new TreeSet<>();
        for (JsonElement e : json.getAsJsonArray()) {
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
                out.add(e.getAsString());
            }
        }
        return out;
    }

    /** Accepts a comma-separated id list. Fails if any entry is malformed. */
    @Override
    public boolean parseAndSet(String text) {
        TreeSet<String> out = new TreeSet<>();
        for (String part : text.split(",")) {
            if (part.isBlank()) {
                continue;
            }
            String n = normalize(part);
            if (n == null) {
                return false;
            }
            out.add(n);
        }
        set(out);
        return true;
    }

    @Override
    public String displayValue() { return get().size() + " entries"; }

    @Override
    public java.util.List<String> suggestions() { return java.util.List.of(String.join(",", get())); }
}
