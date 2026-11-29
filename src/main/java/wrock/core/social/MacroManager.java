package wrock.core.social;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import wrock.config.JsonStore;
import wrock.event.events.KeyEvent;
import wrock.setting.KeyNames;
import wrock.setting.KeybindSetting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Key macros: pressing a key (in game, no screen open) runs a list of lines in order.
 * <ul>
 *   <li>{@code .something}: a Wrock command (cheat toggles still go through the safety gate)</li>
 *   <li>{@code /something}: a server command</li>
 *   <li>anything else: a chat message</li>
 * </ul>
 * Saved to {@code macros.json}.
 */
public final class MacroManager implements JsonStore {
    /** Runs macro lines. */
    public interface Runner {
        void clientCommand(String withoutPrefix);

        void serverCommand(String withoutSlash);

        void chat(String message);
    }

    /** Max lines per macro, so a macro can't flood the server. */
    public static final int MAX_LINES = 10;
    /** Max characters per line (vanilla's chat limit). */
    public static final int MAX_LINE_LENGTH = 256;

    private final Map<Integer, List<String>> macros = new TreeMap<>();
    private Runnable dirty = () -> { };

    /**
     * Adds a line to the macro on {@code key}.
     *
     * @return null on success, or why it failed
     */
    public String addLine(int key, String line) {
        if (key == KeybindSetting.UNBOUND || key < 0) {
            return "Invalid key";
        }
        String l = line.strip();
        if (l.isEmpty()) {
            return "Empty line";
        }
        if (l.length() > MAX_LINE_LENGTH) {
            return "Line longer than " + MAX_LINE_LENGTH + " characters";
        }
        List<String> lines = macros.computeIfAbsent(key, k -> new ArrayList<>());
        if (lines.size() >= MAX_LINES) {
            return "Macro already has " + MAX_LINES + " lines";
        }
        lines.add(l);
        dirty.run();
        return null;
    }

    /** @return whether a macro existed on {@code key} */
    public boolean remove(int key) {
        boolean removed = macros.remove(key) != null;
        if (removed) {
            dirty.run();
        }
        return removed;
    }

    /** @return lines bound to {@code key} (empty if none) */
    public List<String> get(int key) {
        List<String> l = macros.get(key);
        return l == null ? List.of() : Collections.unmodifiableList(l);
    }

    /** @return key code to lines, sorted by key */
    public Map<Integer, List<String>> all() { return Collections.unmodifiableMap(macros); }

    public void clear() {
        if (!macros.isEmpty()) {
            macros.clear();
            dirty.run();
        }
    }

    /**
     * Runs the macro for a key press.
     *
     * @return whether a macro ran
     */
    public boolean handleKey(int key, int action, boolean screenOpen, Runner runner) {
        if (action != KeyEvent.PRESS || screenOpen) {
            return false;
        }
        List<String> lines = macros.get(key);
        if (lines == null) {
            return false;
        }
        for (String line : List.copyOf(lines)) {
            if (line.startsWith(".") && line.length() > 1) {
                runner.clientCommand(line.substring(1));
            } else if (line.startsWith("/") && line.length() > 1) {
                runner.serverCommand(line.substring(1));
            } else {
                runner.chat(line);
            }
        }
        return true;
    }

    @Override public String fileName() { return "macros.json"; }
    @Override public int schemaVersion() { return 1; }

    @Override
    public JsonObject save() {
        JsonObject o = new JsonObject();
        JsonArray arr = new JsonArray();
        for (Map.Entry<Integer, List<String>> e : macros.entrySet()) {
            JsonObject m = new JsonObject();
            m.addProperty("key", KeyNames.name(e.getKey()));
            JsonArray lines = new JsonArray();
            e.getValue().forEach(lines::add);
            m.add("lines", lines);
            arr.add(m);
        }
        o.add("macros", arr);
        return o;
    }

    @Override
    public void load(JsonObject json) {
        macros.clear();
        if (!json.has("macros") || !json.get("macros").isJsonArray()) {
            return;
        }
        for (JsonElement e : json.getAsJsonArray("macros")) {
            try {
                JsonObject m = e.getAsJsonObject();
                int key = KeyNames.parse(m.get("key").getAsString());
                if (key == Integer.MIN_VALUE || key < 0) {
                    continue;
                }
                for (JsonElement line : m.getAsJsonArray("lines")) {
                    Runnable saved = dirty;
                    dirty = () -> { };
                    addLine(key, line.getAsString());
                    dirty = saved;
                }
            } catch (RuntimeException ignored) {
                // Skip malformed macro entries.
            }
        }
    }

    @Override public void setDirtyListener(Runnable onChange) { this.dirty = onChange; }
}
