package wrock.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import wrock.util.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code config/wrock/safety.json}: the server whitelist for {@link wrock.core.SafetyGate}.
 *
 * <p>Kept apart from module profiles on purpose: switching or importing a profile can never
 * change which servers are unlocked. Read once at startup, before any world is joined. A
 * missing file is created empty. A malformed file is left untouched for the user to fix, and
 * the whitelist stays empty (fail closed).</p>
 *
 * <pre>{
 *   "schemaVersion": 1,
 *   "whitelist": ["myserver.example.com", "192.168.1.20:25570"]
 * }</pre>
 */
public final class SafetyConfig {
    public static final int SCHEMA_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Path file;
    private final List<String> whitelist;

    private SafetyConfig(Path file, List<String> whitelist) {
        this.file = file;
        this.whitelist = List.copyOf(whitelist);
    }

    /** @return the config file path */
    public Path file() { return file; }

    /** @return raw whitelist entries as written (the gate normalizes them) */
    public List<String> whitelist() { return whitelist; }

    /** Loads (or creates) {@code dir/safety.json}. Never throws. */
    public static SafetyConfig load(Path dir) {
        Path file = dir.resolve("safety.json");
        if (!Files.exists(file)) {
            SafetyConfig fresh = new SafetyConfig(file, List.of());
            try {
                fresh.save();
            } catch (IOException e) {
                Log.warn("Could not create {}: {}", file, e.toString());
            }
            return fresh;
        }
        try {
            return new SafetyConfig(file, parse(Files.readString(file, StandardCharsets.UTF_8)));
        } catch (IOException | RuntimeException e) {
            Log.error("Could not read {} ({}); server whitelist is empty until it's fixed", file, e.toString());
            return new SafetyConfig(file, List.of());
        }
    }

    /**
     * Parses the JSON text. Unknown keys are ignored. Non-string whitelist entries are skipped.
     *
     * @throws IllegalArgumentException if the root isn't an object or the schema is newer
     */
    public static List<String> parse(String json) {
        JsonElement root = JsonParser.parseString(json);
        if (!root.isJsonObject()) {
            throw new IllegalArgumentException("root must be an object");
        }
        JsonObject obj = root.getAsJsonObject();
        int version = obj.has("schemaVersion") ? obj.get("schemaVersion").getAsInt() : 1;
        if (version > SCHEMA_VERSION) {
            throw new IllegalArgumentException("schemaVersion " + version + " is newer than this client supports");
        }
        List<String> out = new ArrayList<>();
        if (obj.has("whitelist") && obj.get("whitelist").isJsonArray()) {
            for (JsonElement e : obj.getAsJsonArray("whitelist")) {
                if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
                    out.add(e.getAsString());
                }
            }
        }
        return out;
    }

    /** @return a copy with a different whitelist (same file) */
    public SafetyConfig withWhitelist(List<String> entries) {
        return new SafetyConfig(file, entries);
    }

    /** @return the JSON this config serializes to */
    public String toJson() {
        JsonObject obj = new JsonObject();
        obj.addProperty("schemaVersion", SCHEMA_VERSION);
        obj.addProperty("_help", "Servers you own where Wrock's cheat modules may run. Format: host or host:port.");
        JsonArray arr = new JsonArray();
        whitelist.forEach(arr::add);
        obj.add("whitelist", arr);
        return GSON.toJson(obj);
    }

    /** Writes the file atomically. Called only at startup or from a command, never per frame. */
    public void save() throws IOException {
        AtomicFiles.writeString(file, toJson());
    }
}
