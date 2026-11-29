package wrock.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wrock.core.social.FriendManager;
import wrock.core.social.MacroManager;
import wrock.core.social.WaypointManager;
import wrock.testutil.Fixture;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.*;

class ConfigManagerTest {
    @TempDir Path dir;
    long now = 1_000_000;
    final List<Runnable> ioQueue = new ArrayList<>();
    final Executor io = ioQueue::add; // run manually to observe async behavior
    Fixture fx;
    ConfigManager cfg;
    FriendManager friends;
    WaypointManager waypoints;
    MacroManager macros;

    @BeforeEach
    void setUp() {
        fx = new Fixture();
        cfg = newConfig(fx);
        fx.onToggle = cfg::onModuleToggled;
    }

    ConfigManager newConfig(Fixture f) {
        ConfigManager c = new ConfigManager(dir, f.modules, f.notifier, io, () -> now, f.gate::isAllowed);
        friends = new FriendManager();
        waypoints = new WaypointManager();
        macros = new MacroManager();
        c.addStore(friends);
        c.addStore(waypoints);
        c.addStore(macros);
        return c;
    }

    void runIo() {
        List<Runnable> copy = new ArrayList<>(ioQueue);
        ioQueue.clear();
        copy.forEach(Runnable::run);
    }

    Path profile(String name) { return dir.resolve("profiles").resolve(name + ".json"); }

    @Test
    void freshLoadEnablesDefaultModulesOnly() {
        cfg.load();
        assertTrue(fx.overlay().isEnabled());
        assertFalse(fx.aura().isEnabled());
    }

    @Test
    void debouncedAsyncSave() {
        cfg.load();
        fx.aura().range.set(4.5);
        cfg.tick();
        assertTrue(ioQueue.isEmpty(), "nothing written before the debounce window");
        now += 500;
        fx.aura().range.set(5.0); // another change restarts the window
        now += 900;
        cfg.tick();
        assertTrue(ioQueue.isEmpty());
        now += 200;
        cfg.tick();
        assertEquals(1, ioQueue.size(), "one coalesced write");
        assertFalse(Files.exists(profile("default")), "write happens on the IO executor, not in tick()");
        runIo();
        assertTrue(Files.exists(profile("default")));
    }

    @Test
    void roundTripSettingsAndWantedState() {
        cfg.load();
        fx.singleplayer();
        fx.aura().range.set(4.2);
        fx.aura().mode.set(Fixture.Mode.SWITCH);
        fx.aura().keybind().set(82);
        fx.aura().setEnabled(true);
        fx.overlay().setEnabled(false);
        cfg.flushNow();

        Fixture fresh = new Fixture();
        ConfigManager c2 = newConfig(fresh);
        c2.load();
        assertEquals(4.2, fresh.aura().range.value());
        assertEquals(Fixture.Mode.SWITCH, fresh.aura().mode.get());
        assertEquals(82, fresh.aura().keybind().key());
        assertFalse(fresh.overlay().isEnabled(), "non-cheat state restored directly");
        assertFalse(fresh.aura().isEnabled(), "cheat not enabled from disk while the gate is closed");
        assertTrue(c2.wanted().contains("Aura"));
        assertEquals(0, c2.restoreWantedModules(), "still locked in the menu");
        fresh.singleplayer();
        assertEquals(1, c2.restoreWantedModules());
        assertTrue(fresh.aura().isEnabled());
    }

    @Test
    void forceDisableKeepsWantedButUserToggleClearsIt() {
        cfg.load();
        fx.singleplayer();
        fx.aura().setEnabled(true);
        fx.menu(); // gate closes: force-disabled
        assertFalse(fx.aura().isEnabled());
        assertTrue(cfg.wanted().contains("Aura"));
        fx.singleplayer();
        cfg.restoreWantedModules();
        fx.aura().setEnabled(false); // user choice
        assertFalse(cfg.wanted().contains("Aura"));
        cfg.clearWanted();
        assertTrue(cfg.wanted().isEmpty());
    }

    @Test
    void migratesV1Profile() throws Exception {
        Files.createDirectories(dir.resolve("profiles"));
        Files.writeString(profile("default"), """
                {"schemaVersion":1,"modules":{"Aura":{"enabled":true,"key":71,"Range":5.5,"Mode":"MULTI"}}}""");
        cfg.load();
        assertEquals(5.5, fx.aura().range.value());
        assertEquals(Fixture.Mode.MULTI, fx.aura().mode.get());
        assertEquals(71, fx.aura().keybind().key());
        assertTrue(cfg.wanted().contains("Aura"));
        JsonObject migrated = ConfigManager.migrate(JsonParser.parseString(
                "{\"modules\":{\"X\":{\"enabled\":false,\"key\":1}}}"), 2, ConfigManager.MIGRATIONS);
        assertEquals(2, migrated.get("schemaVersion").getAsInt());
        assertEquals(1, migrated.getAsJsonObject("modules").getAsJsonObject("X").getAsJsonObject("settings").get("Keybind").getAsInt());
    }

    @Test
    void newerOrBrokenFilesAreNeverOverwritten() throws Exception {
        Files.createDirectories(dir.resolve("profiles"));
        String newer = "{\"schemaVersion\":99,\"modules\":{}}";
        Files.writeString(profile("default"), newer);
        cfg.load();
        assertTrue(fx.notes.stream().anyMatch(n -> n.startsWith("ERROR:") && n.contains("newer")));
        fx.aura().range.set(2.0);
        now += 5000;
        cfg.tick();
        runIo();
        cfg.flushNow();
        assertEquals(newer, Files.readString(profile("default")));
        // Saving under another name works and becomes active.
        cfg.saveProfileAs("recovered");
        runIo();
        assertTrue(Files.exists(profile("recovered")));
        assertEquals("recovered", cfg.activeProfile());

        Files.writeString(dir.resolve("friends.json"), "{ nope");
        ConfigManager c2 = newConfig(new Fixture());
        c2.load();
        friends.add("Steve");
        c2.flushNow();
        assertEquals("{ nope", Files.readString(dir.resolve("friends.json")));
    }

    @Test
    void profileSaveLoadListDelete() throws Exception {
        cfg.load();
        fx.aura().range.set(2.0);
        cfg.saveProfileAs("pvp");
        fx.aura().range.set(6.0);
        cfg.saveProfileAs("build");
        runIo();
        assertEquals(List.of("build", "pvp"), cfg.listProfiles());
        assertTrue(cfg.loadProfile("pvp"));
        assertEquals(2.0, fx.aura().range.value());
        assertEquals("pvp", cfg.activeProfile());
        assertFalse(cfg.loadProfile("missing"));
        assertThrows(IllegalArgumentException.class, () -> cfg.loadProfile("../evil"));
        assertTrue(cfg.deleteProfile("pvp"));
        assertEquals(ConfigManager.DEFAULT_PROFILE, cfg.activeProfile());
        assertFalse(cfg.deleteProfile("pvp"));
        cfg.flushNow();
        runIo();
        String client = Files.readString(dir.resolve("client.json"));
        assertTrue(client.contains("\"activeProfile\": \"default\""));
    }

    @Test
    void loadingAProfileResetsModulesItDoesNotMention() throws Exception {
        cfg.load();
        fx.aura().range.set(6.0);
        Files.createDirectories(dir.resolve("profiles"));
        Files.writeString(profile("empty"), "{\"schemaVersion\":2,\"modules\":{}}");
        cfg.loadProfile("empty");
        assertEquals(3.0, fx.aura().range.value());
        assertTrue(fx.overlay().isEnabled());
    }

    @Test
    void exportAndImport() throws Exception {
        cfg.load();
        fx.aura().range.set(5.0);
        Path exported = cfg.exportProfile("share");
        runIo();
        assertTrue(Files.exists(exported));
        assertEquals(List.of("share"), cfg.listExports());
        assertNull(cfg.importProfile("share", "imported"));
        runIo();
        fx.aura().range.set(1.0);
        assertTrue(cfg.loadProfile("imported"));
        assertEquals(5.0, fx.aura().range.value());
        assertNotNull(cfg.importProfile("nothere", "x"));
        Files.writeString(dir.resolve("exports").resolve("bad.json"), "[1,2]");
        assertNotNull(cfg.importProfile("bad", "x"));
        Files.writeString(dir.resolve("exports").resolve("nomods.json"), "{\"schemaVersion\":2}");
        assertTrue(cfg.importProfile("nomods", "x").contains("modules"));
    }

    @Test
    void storesPersist() {
        cfg.load();
        friends.add("Alex");
        waypoints.add("base", "sp:world", "minecraft:overworld", 1, 64, -3);
        macros.addLine(71, ".toggle Aura");
        cfg.flushNow();

        ConfigManager c2 = newConfig(new Fixture());
        c2.load();
        assertTrue(friends.isFriend("alex"));
        assertEquals(64, waypoints.get("sp:world", "BASE").y());
        assertEquals(List.of(".toggle Aura"), macros.get(71));
    }

    @Test
    void loadSeesAQueuedSaveOfTheSameFile() {
        cfg.load();
        fx.aura().range.set(4.0);
        cfg.saveProfileAs("queued");   // write queued on the IO executor, not yet run
        assertFalse(Files.exists(profile("queued")));
        fx.aura().range.set(1.5);
        cfg.saveProfileAs("other");
        assertTrue(cfg.loadProfile("queued"), "pending write is flushed before reading");
        assertEquals(4.0, fx.aura().range.value());
    }

    @Test
    void namesValidated() {
        assertTrue(ConfigManager.isValidName("my-profile_2"));
        assertFalse(ConfigManager.isValidName("a/b"));
        assertFalse(ConfigManager.isValidName(""));
        assertFalse(ConfigManager.isValidName("x".repeat(33)));
    }
}
