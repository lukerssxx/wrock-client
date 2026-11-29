package wrock.command;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wrock.config.ConfigManager;
import wrock.config.SafetyConfig;
import wrock.config.WhitelistEditor;
import wrock.core.SafetyGate;
import wrock.core.social.FriendManager;
import wrock.core.social.MacroManager;
import wrock.core.social.WaypointManager;
import wrock.testutil.Fixture;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommandManagerTest {
    @TempDir Path dir;
    Fixture fx;
    ConfigManager config;
    FriendManager friends;
    MacroManager macros;
    WaypointManager waypoints;
    CommandManager cm;
    boolean panicked;
    String worldKey = "sp:testworld";
    final List<String> out = new ArrayList<>();
    final CommandSource src = new CommandSource() {
        @Override public void info(String m) { out.add("I:" + m); }
        @Override public void success(String m) { out.add("S:" + m); }
        @Override public void error(String m) { out.add("E:" + m); }
    };

    @BeforeEach
    void setUp() {
        fx = new Fixture();
        config = new ConfigManager(dir, fx.modules, fx.notifier, Runnable::run, System::currentTimeMillis, fx.gate::isAllowed);
        fx.onToggle = config::onModuleToggled;
        friends = new FriendManager();
        macros = new MacroManager();
        waypoints = new WaypointManager();
        Environment env = new Environment() {
            @Override public String worldKey() { return worldKey; }
            @Override public String dimension() { return "minecraft:overworld"; }
            @Override public int[] blockPos() { return worldKey == null ? null : new int[] {10, 64, -20}; }
            @Override public Collection<String> onlinePlayers() { return List.of("Steve", "Alex"); }
            @Override public String serverAddress() { return null; }
            @Override public void closeScreens() { }
        };
        WhitelistEditor wl = new WhitelistEditor(SafetyConfig.load(dir), fx.gate, config);
        cm = new CommandManager(new CommandServices(fx.modules, config, friends, macros, waypoints, wl, env, () -> {
            panicked = true;
            fx.modules.disableAll();
        }));
    }

    String last() { return out.get(out.size() - 1); }

    List<String> suggest(String input) {
        Suggestions s = cm.suggest(input, input.length(), src).join();
        return s.getList().stream().map(Suggestion::getText).toList();
    }

    @Test
    void prefixDetection() {
        assertTrue(CommandManager.isCommand(".toggle Aura"));
        assertTrue(CommandManager.isCommand(".t"));
        assertFalse(CommandManager.isCommand("."));
        assertFalse(CommandManager.isCommand("..."));
        assertFalse(CommandManager.isCommand(". hi"));
        assertFalse(CommandManager.isCommand("hello"));
        assertFalse(CommandManager.isCommand("/gamemode creative"));
    }

    @Test
    void toggleRespectsGate() {
        assertFalse(cm.execute("toggle Aura", src));
        assertTrue(last().startsWith("E:Aura is locked"));
        fx.singleplayer();
        assertTrue(cm.execute("t aura", src));
        assertTrue(fx.aura().isEnabled());
        assertEquals("S:Aura enabled", last());
        assertTrue(cm.execute("toggle Aura", src));
        assertFalse(fx.aura().isEnabled());
    }

    @Test
    void unknownCommandAndModule() {
        assertFalse(cm.execute("fly", src));
        assertTrue(last().contains("Unknown command 'fly'"));
        assertFalse(cm.execute("toggle Nope", src));
        assertTrue(last().contains("Unknown module: Nope"));
    }

    @Test
    void bindAndUnbind() {
        assertTrue(cm.execute("bind Aura r", src));
        assertEquals(82, fx.aura().keybind().key());
        assertFalse(cm.execute("bind Aura notakey", src));
        assertTrue(cm.execute("unbind Aura", src));
        assertFalse(fx.aura().keybind().isBound());
    }

    @Test
    void setAndGet() {
        assertTrue(cm.execute("set Aura Range 4.27", src));
        assertEquals(4.3, fx.aura().range.value());
        assertEquals("S:Aura > Range = 4.3", last());
        assertTrue(cm.execute("set Aura Through_walls on", src));
        assertTrue(fx.aura().walls.isOn());
        assertTrue(cm.execute("set Aura \"Through walls\" off", src));
        assertFalse(fx.aura().walls.isOn());
        assertTrue(cm.execute("set Aura targets mobs, animals", src));
        assertEquals(List.of("Mobs", "Animals"), List.copyOf(fx.aura().targets.get()));
        assertFalse(cm.execute("set Aura Range banana", src));
        assertTrue(last().startsWith("E:Invalid value"));
        assertFalse(cm.execute("set Aura Nope 1", src));
        assertTrue(cm.execute("get Aura Range", src));
        assertTrue(last().contains("Range = 4.3"));
        out.clear();
        assertTrue(cm.execute("get Aura", src));
        assertEquals(1 + fx.aura().settings().size(), out.size());
    }

    @Test
    void tabCompletion() {
        assertTrue(suggest(".").containsAll(List.of("toggle", "bind", "set", "config", "help")));
        assertEquals(List.of("toggle"), suggest(".tog"));
        assertEquals(List.of("Aura"), suggest(".toggle a"));
        assertTrue(suggest(".set Aura ").containsAll(List.of("Keybind", "Range", "Mode", "Through_walls", "Targets")));
        assertEquals(List.of("single", "switch"), suggest(".set Aura Mode s"));
        assertEquals(List.of("toggle", "true"), suggest(".set Aura Through_walls t"));
        assertTrue(suggest(".friend add ").containsAll(List.of("Steve", "Alex")));
        // Ranges index into the full chat-box text, prefix included.
        Suggestions s = cm.suggest(".toggle a", 9, src).join();
        assertEquals(8, s.getRange().getStart());
    }

    @Test
    void configCommands() {
        config.load();
        fx.aura().range.set(2.0);
        assertTrue(cm.execute("config save pvp", src));
        assertEquals("pvp", config.activeProfile());
        fx.aura().range.set(6.0);
        assertTrue(cm.execute("config save build", src));
        assertTrue(cm.execute("config load pvp", src));
        assertEquals(2.0, fx.aura().range.value());
        assertFalse(cm.execute("config load ghost", src));
        assertFalse(cm.execute("config save ../x", src));
        out.clear();
        assertTrue(cm.execute("config list", src));
        assertTrue(out.contains("I:* pvp"));
        assertTrue(cm.execute("config export share", src));
        assertTrue(cm.execute("config import share copy", src));
        assertTrue(config.listProfiles().contains("copy"));
        assertTrue(cm.execute("config delete pvp", src));
        assertEquals("default", config.activeProfile());
        assertTrue(cm.execute("cfg list", src), "alias works");
    }

    @Test
    void friendCommands() {
        assertTrue(cm.execute("friend add Steve", src));
        assertTrue(friends.isFriend("steve"));
        assertFalse(cm.execute("friend add steve", src));
        assertTrue(last().contains("already"));
        assertFalse(cm.execute("friend add bad-name!", src));
        assertTrue(cm.execute("f list", src));
        assertTrue(last().contains("Steve"));
        assertTrue(cm.execute("friend remove STEVE", src));
        assertFalse(cm.execute("friend remove Steve", src));
    }

    @Test
    void macroCommands() {
        assertTrue(cm.execute("macro add g .toggle Aura", src));
        assertTrue(cm.execute("macro add g /time set day", src));
        assertEquals(List.of(".toggle Aura", "/time set day"), macros.get(71));
        assertFalse(cm.execute("macro add nokey hi", src));
        assertTrue(cm.execute("macro list", src));
        assertTrue(last().startsWith("I:G: "));
        assertTrue(cm.execute("macro remove G", src));
        assertFalse(cm.execute("macro remove G", src));
    }

    @Test
    void waypointCommands() {
        assertTrue(cm.execute("waypoint add home", src));
        assertEquals(64, waypoints.get(worldKey, "home").y());
        assertTrue(cm.execute("wp add mine 100 12 -300", src));
        assertEquals(-300, waypoints.get(worldKey, "mine").z());
        assertFalse(cm.execute("wp add home", src));
        out.clear();
        assertTrue(cm.execute("wp list", src));
        assertEquals(2, out.size());
        assertTrue(cm.execute("wp remove home", src));
        worldKey = null;
        assertFalse(cm.execute("wp add x", src));
        assertTrue(last().contains("Join a world"));
    }

    @Test
    void whitelistCommandsDriveTheGate() {
        fx.probe.inWorld = true;
        fx.probe.address = "my.server.net";
        fx.gate.refresh();
        assertEquals(SafetyGate.Status.BLOCKED, fx.gate.status());
        assertTrue(cm.execute("whitelist add my.server.net", src));
        assertEquals(SafetyGate.Status.WHITELISTED, fx.gate.status());
        assertFalse(cm.execute("whitelist add my.server.net", src));
        assertTrue(cm.execute("whitelist list", src));
        assertTrue(last().contains("my.server.net:25565"));
        assertTrue(cm.execute("whitelist remove my.server.net", src));
        assertEquals(SafetyGate.Status.BLOCKED, fx.gate.status());
        assertFalse(cm.execute("whitelist add bad:port", src));
        assertEquals(List.of(), SafetyConfig.load(dir).whitelist());
    }

    @Test
    void panicAndHelp() {
        fx.singleplayer();
        fx.aura().setEnabled(true);
        assertTrue(cm.execute("panic", src));
        assertTrue(panicked);
        assertFalse(fx.aura().isEnabled());
        out.clear();
        assertTrue(cm.execute("help", src));
        assertEquals(1 + cm.commands().size(), out.size());
        assertTrue(cm.execute("help t", src));
        assertTrue(out.get(out.size() - 2).contains(".toggle <module>"));
        assertFalse(cm.execute("help nothing", src));
    }

    @Test
    void modulesListing() {
        out.clear();
        assertTrue(cm.execute("modules", src));
        assertTrue(out.stream().anyMatch(l -> l.contains("Combat: Aura")));
        assertTrue(cm.execute("modules movement", src));
        assertEquals("I:Movement: Glide", last());
        assertFalse(cm.execute("modules nope", src));
    }
}
