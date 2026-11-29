package wrock.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import wrock.module.Module;
import wrock.module.ModuleManager;
import wrock.module.Notifier;
import wrock.setting.Setting;
import wrock.util.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Module profiles and the small JSON stores (friends, waypoints, macros).
 *
 * <h2>Files ({@code config/wrock/})</h2>
 * <pre>
 * client.json           {"schemaVersion":1, "activeProfile":"default"}
 * profiles/&lt;name&gt;.json {"schemaVersion":2, "modules":{"LightESP":{"enabled":true,"settings":{...}}}}
 * exports/&lt;name&gt;.json  profile copies for sharing (.config export / import)
 * friends.json, waypoints.json, macros.json   (see each {@link JsonStore})
 * safety.json           server whitelist ({@link SafetyConfig}; never part of a profile)
 * </pre>
 *
 * <h2>Rules</h2>
 * <ul>
 *   <li><b>Versioned.</b> Every file has {@code schemaVersion}. Older profiles are migrated
 *   step by step ({@link #MIGRATIONS}). A <em>newer</em> or malformed file is never overwritten:
 *   it's loaded as defaults and marked read-only until you save under another name.</li>
 *   <li><b>Debounced and async.</b> Changes mark the file dirty. {@link #tick()} serializes it
 *   on the client thread once {@link #DEBOUNCE_MS} has passed with no further change, then the
 *   write happens on the IO executor. Back-to-back writes to one file collapse into the latest.
 *   {@link #flushNow()} writes synchronously (shutdown).</li>
 *   <li><b>Atomic.</b> Writes go through {@link AtomicFiles} (temp file, then rename).</li>
 *   <li><b>Cheat modules restore through the gate.</b> A profile records which modules you
 *   <em>want</em> on. Cheat modules are re-enabled by {@link #restoreWantedModules()} when you
 *   join a world the safety gate allows, never directly from disk.</li>
 * </ul>
 */
public final class ConfigManager {
    public static final int PROFILE_SCHEMA = 2;
    public static final int CLIENT_SCHEMA = 1;
    public static final long DEBOUNCE_MS = 1000;
    public static final String DEFAULT_PROFILE = "default";
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_\\-]{1,32}");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** Upgrades a profile JSON from {@code from} to {@code from + 1}. */
    @FunctionalInterface
    public interface Migration {
        JsonObject apply(JsonObject json);
    }

    /**
     * Profile migrations, keyed by source version.
     * <ul>
     *   <li>v1 (pre-release, flat): {@code {"modules":{"X":{"enabled":true,"key":82,"Range":4.0}}}}.
     *   v2 moves settings under {@code "settings"} and the key into the {@code Keybind}
     *   setting.</li>
     * </ul>
     */
    public static final Map<Integer, Migration> MIGRATIONS = Map.of(1, ConfigManager::migrateV1toV2);

    private final Path dir;
    private final Path profilesDir;
    private final Path exportsDir;
    private final ModuleManager modules;
    private final Notifier notifier;
    private final Executor io;
    private final LongSupplier clockMs;
    private final java.util.function.BooleanSupplier cheatsAllowed;
    private final List<JsonStore> stores = new ArrayList<>();
    private final Map<Path, String> pendingWrites = new LinkedHashMap<>();
    private final Object writeLock = new Object();
    private final Set<String> wanted = new LinkedHashSet<>();
    private final Set<JsonStore> dirtyStores = new HashSet<>();
    private final Set<Path> readOnly = new HashSet<>();

    private String activeProfile = DEFAULT_PROFILE;
    private boolean profileDirty;
    private boolean clientDirty;
    private long lastChangeMs;
    private boolean applying;

    /**
     * @param io            executor that runs file writes off the client thread (a single-thread
     *                      executor in game, a direct executor in tests)
     * @param cheatsAllowed whether the safety gate allows cheat modules right now
     */
    public ConfigManager(Path dir, ModuleManager modules, Notifier notifier, Executor io, LongSupplier clockMs,
                         java.util.function.BooleanSupplier cheatsAllowed) {
        this.dir = dir;
        this.profilesDir = dir.resolve("profiles");
        this.exportsDir = dir.resolve("exports");
        this.modules = modules;
        this.notifier = notifier;
        this.io = io;
        this.clockMs = clockMs;
        this.cheatsAllowed = cheatsAllowed;
        for (Module m : modules.all()) {
            for (Setting<?> s : m.settings()) {
                s.onChange((o, n) -> markProfileDirty());
            }
        }
    }

    /** Adds a store saved to its own file. Call before {@link #load()}. */
    public void addStore(JsonStore store) {
        stores.add(store);
        store.setDirtyListener(() -> {
            dirtyStores.add(store);
            lastChangeMs = clockMs.getAsLong();
        });
    }

    // ---------------------------------------------------------------- loading

    /** Loads client.json, the active profile and every store. Never throws. */
    public void load() {
        JsonObject client = readJson(dir.resolve("client.json"), CLIENT_SCHEMA, Map.of());
        if (client != null && client.has("activeProfile") && isValidName(client.get("activeProfile").getAsString())) {
            activeProfile = client.get("activeProfile").getAsString();
        }
        applyProfile(readProfile(activeProfile));
        for (JsonStore store : stores) {
            JsonObject json = readJson(dir.resolve(store.fileName()), store.schemaVersion(), Map.of());
            if (json != null) {
                store.load(json);
            }
        }
    }

    private JsonObject readProfile(String name) {
        Path file = profileFile(name);
        return readJson(file, PROFILE_SCHEMA, MIGRATIONS);
    }

    /**
     * Reads and migrates a JSON file.
     *
     * @return the migrated object, or null if the file is missing, malformed or too new (the last
     *         two are marked read-only and reported)
     */
    JsonObject readJson(Path file, int currentVersion, Map<Integer, Migration> migrations) {
        // Read-after-write: if a save of this file is still queued, write it out first.
        writePending(file);
        if (!Files.exists(file)) {
            return null;
        }
        try {
            JsonObject json = migrate(JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)),
                    currentVersion, migrations);
            readOnly.remove(file);
            return json;
        } catch (IOException | JsonParseException | IllegalArgumentException | IllegalStateException e) {
            readOnly.add(file);
            String msg = file.getFileName() + " couldn't be loaded (" + e.getMessage() + "); it won't be overwritten";
            Log.error(msg);
            notifier.notify(Notifier.Level.ERROR, msg);
            return null;
        }
    }

    /**
     * Migrates {@code root} to {@code currentVersion}.
     *
     * @throws IllegalArgumentException if it isn't an object, is newer than supported, or a
     *                                  migration step is missing
     */
    public static JsonObject migrate(JsonElement root, int currentVersion, Map<Integer, Migration> migrations) {
        if (root == null || !root.isJsonObject()) {
            throw new IllegalArgumentException("root is not a JSON object");
        }
        JsonObject json = root.getAsJsonObject();
        int version = json.has("schemaVersion") ? json.get("schemaVersion").getAsInt() : 1;
        if (version > currentVersion) {
            throw new IllegalArgumentException("schemaVersion " + version + " is newer than supported (" + currentVersion + ")");
        }
        while (version < currentVersion) {
            Migration m = migrations.get(version);
            if (m == null) {
                throw new IllegalArgumentException("no migration from schemaVersion " + version);
            }
            json = m.apply(json.deepCopy());
            version++;
            json.addProperty("schemaVersion", version);
        }
        return json;
    }

    static JsonObject migrateV1toV2(JsonObject v1) {
        JsonObject out = new JsonObject();
        JsonObject modulesOut = new JsonObject();
        if (v1.has("modules") && v1.get("modules").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : v1.getAsJsonObject("modules").entrySet()) {
                if (!e.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject flat = e.getValue().getAsJsonObject();
                JsonObject mod = new JsonObject();
                JsonObject settings = new JsonObject();
                for (Map.Entry<String, JsonElement> f : flat.entrySet()) {
                    switch (f.getKey()) {
                        case "enabled" -> mod.add("enabled", f.getValue());
                        case "key" -> settings.add("Keybind", f.getValue());
                        default -> settings.add(f.getKey(), f.getValue());
                    }
                }
                mod.add("settings", settings);
                modulesOut.add(e.getKey(), mod);
            }
        }
        out.add("modules", modulesOut);
        return out;
    }

    /**
     * Resets every module to defaults, then applies {@code profile} (may be null for a fresh
     * profile). Non-cheat modules take their enabled state immediately; cheat modules are recorded
     * as wanted and switched on only if the gate allows right now.
     */
    public void applyProfile(JsonObject profile) {
        applying = true;
        try {
            wanted.clear();
            JsonObject mods = profile != null && profile.has("modules") && profile.get("modules").isJsonObject()
                    ? profile.getAsJsonObject("modules") : new JsonObject();
            for (Module m : modules.all()) {
                for (Setting<?> s : m.settings()) {
                    s.reset();
                }
                boolean enable = m.isDefaultEnabled();
                JsonElement entry = mods.get(m.name());
                if (entry != null && entry.isJsonObject()) {
                    JsonObject o = entry.getAsJsonObject();
                    if (o.has("settings") && o.get("settings").isJsonObject()) {
                        for (Map.Entry<String, JsonElement> s : o.getAsJsonObject("settings").entrySet()) {
                            m.setting(s.getKey()).ifPresent(setting -> setting.fromJson(s.getValue()));
                        }
                    }
                    if (o.has("enabled") && o.get("enabled").isJsonPrimitive()) {
                        enable = o.get("enabled").getAsBoolean();
                    }
                }
                if (!m.isToggleable()) {
                    continue; // action modules (ClickGUI, HUD editor) only carry settings
                }
                if (enable) {
                    wanted.add(m.name());
                }
                if (!m.isCheat() || !enable) {
                    if (m.isEnabled() != enable) {
                        if (enable) {
                            m.setEnabled(true);
                        } else {
                            m.forceDisable();
                        }
                    }
                } else if (!m.isEnabled() && cheatsAllowed.getAsBoolean()) {
                    m.setEnabled(true);
                }
            }
        } finally {
            applying = false;
        }
        profileDirty = false;
    }

    /**
     * Turns on every wanted cheat module that's currently off. Called on the first tick of a
     * world the safety gate allows. Each goes through {@link Module#setEnabled}, so the gate
     * decides.
     *
     * @return how many were enabled
     */
    public int restoreWantedModules() {
        int n = 0;
        if (!cheatsAllowed.getAsBoolean()) {
            return 0;
        }
        applying = true;
        try {
            for (Module m : modules.all()) {
                if (wanted.contains(m.name()) && !m.isEnabled() && m.setEnabled(true)) {
                    n++;
                }
            }
        } finally {
            applying = false;
        }
        return n;
    }

    /** Called through {@code ModuleContext.moduleToggled} for user toggles. */
    public void onModuleToggled(Module module, boolean enabled) {
        if (applying) {
            return;
        }
        if (enabled) {
            wanted.add(module.name());
        } else {
            wanted.remove(module.name());
        }
        markProfileDirty();
    }

    /** Forgets every wanted module (the {@code .panic} command). */
    public void clearWanted() {
        wanted.clear();
        markProfileDirty();
    }

    /** @return names of modules the active profile wants on */
    public Set<String> wanted() { return Set.copyOf(wanted); }

    // ---------------------------------------------------------------- saving

    /** Marks the active profile as changed. */
    public void markProfileDirty() {
        if (applying) {
            return;
        }
        profileDirty = true;
        lastChangeMs = clockMs.getAsLong();
    }

    /** Call once per client tick: writes dirty files once changes have settled. */
    public void tick() {
        if ((profileDirty || clientDirty || !dirtyStores.isEmpty())
                && clockMs.getAsLong() - lastChangeMs >= DEBOUNCE_MS) {
            flushDirty(false);
        }
    }

    /** Serializes and writes everything dirty right now, on this thread (shutdown). */
    public void flushNow() {
        flushDirty(true);
    }

    private void flushDirty(boolean sync) {
        if (profileDirty) {
            write(profileFile(activeProfile), toJson(snapshotProfile()), sync);
            profileDirty = false;
        }
        if (clientDirty) {
            JsonObject c = new JsonObject();
            c.addProperty("schemaVersion", CLIENT_SCHEMA);
            c.addProperty("activeProfile", activeProfile);
            write(dir.resolve("client.json"), toJson(c), sync);
            clientDirty = false;
        }
        for (JsonStore s : stores) {
            if (dirtyStores.remove(s)) {
                JsonObject j = new JsonObject();
                j.addProperty("schemaVersion", s.schemaVersion());
                s.save().entrySet().forEach(e -> j.add(e.getKey(), e.getValue()));
                write(dir.resolve(s.fileName()), toJson(j), sync);
            }
        }
        if (sync) {
            drain();
        }
    }

    /** @return the current module state as profile JSON */
    public JsonObject snapshotProfile() {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", PROFILE_SCHEMA);
        JsonObject mods = new JsonObject();
        for (Module m : modules.all()) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.isCheat() ? wanted.contains(m.name()) : m.isEnabled());
            JsonObject settings = new JsonObject();
            for (Setting<?> s : m.settings()) {
                settings.add(s.name(), s.toJson());
            }
            o.add("settings", settings);
            mods.add(m.name(), o);
        }
        root.add("modules", mods);
        return root;
    }

    /** Queues a write. Writes to one path collapse into the newest content. */
    public void writeAsync(Path file, String content) {
        write(file, content, false);
    }

    private void write(Path file, String content, boolean sync) {
        if (readOnly.contains(file)) {
            Log.warn("Not saving {}: it's read-only until fixed or saved under a new name", file.getFileName());
            return;
        }
        synchronized (pendingWrites) {
            pendingWrites.put(file, content);
        }
        if (!sync) {
            io.execute(() -> writePending(file));
        }
    }

    private void writePending(Path file) {
        synchronized (writeLock) {
            String content;
            synchronized (pendingWrites) {
                content = pendingWrites.remove(file);
            }
            if (content == null) {
                return; // a newer write already handled it
            }
            try {
                AtomicFiles.writeString(file, content);
            } catch (IOException e) {
                Log.error("Saving {} failed: {}", file, e.toString());
                notifier.notify(Notifier.Level.ERROR, "Saving " + file.getFileName() + " failed");
            }
        }
    }

    private void drain() {
        List<Path> paths;
        synchronized (pendingWrites) {
            paths = new ArrayList<>(pendingWrites.keySet());
        }
        for (Path p : paths) {
            writePending(p);
        }
    }

    // ---------------------------------------------------------------- profiles

    /** @return whether {@code name} is a valid profile/export name */
    public static boolean isValidName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    public String activeProfile() { return activeProfile; }

    /** @return saved profile names, sorted (the active one included even if not yet written) */
    public List<String> listProfiles() {
        Set<String> names = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        names.add(activeProfile);
        names.addAll(listJson(profilesDir));
        return List.copyOf(names);
    }

    /** @return {@code .json} files in {@code exports/}, without extension */
    public List<String> listExports() {
        return List.copyOf(listJson(exportsDir));
    }

    private static List<String> listJson(Path dir) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5))
                    .filter(ConfigManager::isValidName)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /**
     * Saves the current state as profile {@code name} and makes it active.
     *
     * @throws IllegalArgumentException for an invalid name
     */
    public void saveProfileAs(String name) {
        requireName(name);
        readOnly.remove(profileFile(name));
        setActive(name);
        write(profileFile(name), toJson(snapshotProfile()), false);
        profileDirty = false;
    }

    /**
     * Switches to profile {@code name}. The current profile's pending changes are saved first.
     *
     * @return false if no such profile exists
     */
    public boolean loadProfile(String name) {
        requireName(name);
        writePending(profileFile(name));
        if (!Files.exists(profileFile(name))) {
            return false;
        }
        if (profileDirty) {
            write(profileFile(activeProfile), toJson(snapshotProfile()), false);
            profileDirty = false;
        }
        JsonObject json = readProfile(name);
        setActive(name);
        applyProfile(json);
        return true;
    }

    /**
     * Deletes a saved profile. Deleting the active profile switches to {@link #DEFAULT_PROFILE}
     * (keeping the current module state).
     *
     * @return false if it didn't exist
     */
    public boolean deleteProfile(String name) {
        requireName(name);
        Path file = profileFile(name);
        try {
            boolean existed = Files.deleteIfExists(file);
            synchronized (pendingWrites) {
                pendingWrites.remove(file);
            }
            if (name.equalsIgnoreCase(activeProfile)) {
                setActive(DEFAULT_PROFILE);
                markProfileDirty();
            }
            return existed;
        } catch (IOException e) {
            throw new IllegalStateException("Couldn't delete " + file.getFileName() + ": " + e.getMessage(), e);
        }
    }

    /**
     * Writes the current state to {@code exports/<name>.json}.
     *
     * @return the export path
     */
    public Path exportProfile(String name) {
        requireName(name);
        Path file = exportsDir.resolve(name + ".json");
        write(file, toJson(snapshotProfile()), false);
        return file;
    }

    /**
     * Copies {@code exports/<exportName>.json} into {@code profiles/<profileName>.json} after
     * validating and migrating it. It doesn't switch to it.
     *
     * @return null on success, or the reason it failed
     */
    public String importProfile(String exportName, String profileName) {
        requireName(exportName);
        requireName(profileName);
        Path src = exportsDir.resolve(exportName + ".json");
        if (!Files.exists(src)) {
            return "No export called " + exportName + " in " + exportsDir;
        }
        try {
            JsonObject json = migrate(JsonParser.parseString(Files.readString(src, StandardCharsets.UTF_8)),
                    PROFILE_SCHEMA, MIGRATIONS);
            if (!json.has("modules") || !json.get("modules").isJsonObject()) {
                return "Not a Wrock profile (no \"modules\" object)";
            }
            readOnly.remove(profileFile(profileName));
            write(profileFile(profileName), toJson(json), false);
            return null;
        } catch (IOException | JsonParseException | IllegalArgumentException | IllegalStateException e) {
            return "Invalid export: " + e.getMessage();
        }
    }

    private void setActive(String name) {
        if (!name.equals(activeProfile)) {
            activeProfile = name;
            clientDirty = true;
            lastChangeMs = clockMs.getAsLong();
        }
    }

    private Path profileFile(String name) {
        return profilesDir.resolve(name + ".json");
    }

    public Path directory() { return dir; }
    public Path exportsDirectory() { return exportsDir; }

    private static void requireName(String name) {
        if (!isValidName(name)) {
            throw new IllegalArgumentException("Invalid name '" + name + "' (use 1-32 letters, digits, _ or -)");
        }
    }

    private static String toJson(JsonObject o) {
        return GSON.toJson(o);
    }
}
