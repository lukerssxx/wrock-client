package wrock.module;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import wrock.core.SafetyGate;
import wrock.core.SafetyGateTest;
import wrock.event.EventBus;
import wrock.event.Event;
import wrock.event.Subscribe;
import wrock.event.events.KeyEvent;
import wrock.setting.BoolSetting;
import wrock.util.Profiler;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ModuleTest {
    static final class Ping extends Event { }

    @Module.Info(name = "Cheaty", description = "test cheat", category = Category.COMBAT, key = 82)
    static final class Cheaty extends Module {
        int enables, disables, ticks, pings;
        final BoolSetting flag = add(new BoolSetting("Flag", "", false));
        @Override protected void onEnable() { enables++; }
        @Override protected void onDisable() { disables++; }
        @Override protected void onTick() { ticks++; }
        @Subscribe void on(Ping p) { pings++; }
    }

    @Module.Info(name = "Visual", description = "ui", category = Category.CLIENT, cheat = false)
    static final class Visual extends Module { }

    @Module.Info(name = "Broken", description = "throws", category = Category.MISC, cheat = false)
    static final class Broken extends Module {
        @Override protected void onTick() { throw new RuntimeException("tick failure"); }
    }

    @Module.Info(name = "Needy", description = "needs something missing", category = Category.RENDER, cheat = false)
    static final class Needy extends Module {
        String missing = "a renderer it can't hook";
        int enables;
        @Override protected String unavailableReason() { return missing; }
        @Override protected void onEnable() { enables++; }
    }

    static final class NoInfo extends Module { }

    @Module.Info(name = "Dup Name", description = "", category = Category.MISC)
    static final class BadName extends Module { }

    @Module.Info(name = "Cheaty", description = "", category = Category.MISC)
    static final class SameName extends Module { }

    static final class Ctx implements ModuleContext {
        final EventBus bus = new EventBus((n, e, t) -> { throw new AssertionError(t); });
        final SafetyGateTest.FakeProbe probe = new SafetyGateTest.FakeProbe();
        final SafetyGate gate = new SafetyGate(probe, List.of());
        final List<String> notes = new ArrayList<>();
        final Notifier notifier = (level, msg) -> notes.add(level + ":" + msg);
        final Profiler profiler = new Profiler();
        @Override public EventBus bus() { return bus; }
        @Override public SafetyGate gate() { return gate; }
        @Override public Notifier notifier() { return notifier; }
        @Override public Profiler profiler() { return profiler; }
    }

    Ctx ctx;
    ModuleManager manager;
    Cheaty cheaty;
    Visual visual;

    @BeforeEach
    void setUp() {
        ctx = new Ctx();
        manager = new ModuleManager(ctx);
        manager.registerAll(List.of(Cheaty.class, Visual.class));
        cheaty = manager.get(Cheaty.class);
        visual = manager.get(Visual.class);
    }

    void singleplayer() {
        ctx.probe.inWorld = true;
        ctx.probe.hosting = true;
        ctx.gate.refresh();
    }

    @Test
    void metadataFromAnnotation() {
        assertEquals("Cheaty", cheaty.name());
        assertEquals(Category.COMBAT, cheaty.category());
        assertTrue(cheaty.isCheat());
        assertEquals(82, cheaty.keybind().key());
        assertEquals("Keybind", cheaty.settings().get(0).name());
        assertTrue(cheaty.setting("flag").isPresent());
        assertFalse(visual.isCheat());
        assertEquals(-1, visual.keybind().key(), "unbound by default");
    }

    @Test
    void gateBlocksCheatsOutsideAllowedWorlds() {
        assertFalse(cheaty.setEnabled(true));
        assertFalse(cheaty.isEnabled());
        assertEquals(0, cheaty.enables);
        assertTrue(ctx.notes.get(ctx.notes.size() - 1).startsWith("WARNING:Cheaty is locked"));
        assertTrue(visual.setEnabled(true), "non-cheat modules ignore the gate");
    }

    @Test
    void enableRegistersAndDisableUnregisters() {
        singleplayer();
        assertTrue(cheaty.setEnabled(true));
        assertEquals(1, cheaty.enables);
        ctx.bus.post(new Ping());
        assertEquals(1, cheaty.pings);
        assertTrue(cheaty.toggle());
        assertEquals(1, cheaty.disables);
        ctx.bus.post(new Ping());
        assertEquals(1, cheaty.pings, "disabled modules get no events");
        assertFalse(cheaty.setEnabled(false), "no-op when already off");
    }

    @Test
    void leavingAllowedStateForceDisablesCheats() {
        singleplayer();
        cheaty.setEnabled(true);
        visual.setEnabled(true);
        ctx.probe.hosting = false;
        ctx.probe.address = "someone-elses.server";
        ctx.gate.refresh();
        assertFalse(cheaty.isEnabled());
        assertEquals(1, cheaty.disables);
        assertTrue(visual.isEnabled());
        assertTrue(ctx.notes.stream().anyMatch(n -> n.contains("1 cheat module disabled")));
    }

    @Test
    void tickOnlyReachesEnabledModules() {
        singleplayer();
        manager.tick();
        assertEquals(0, cheaty.ticks);
        cheaty.setEnabled(true);
        manager.tick();
        manager.tick();
        assertEquals(2, cheaty.ticks);
        assertNotNull(ctx.profiler.section("module.Cheaty"));
    }

    @Test
    void throwingModuleIsDisabledNotFatal() {
        Broken broken = manager.register(new Broken());
        broken.setEnabled(true);
        manager.tick();
        assertFalse(broken.isEnabled());
        assertTrue(ctx.notes.stream().anyMatch(n -> n.startsWith("ERROR:Broken crashed")));
    }

    @Test
    void keybindDispatch() {
        singleplayer();
        assertFalse(manager.handleKey(82, KeyEvent.PRESS, true), "ignored while a screen is open");
        assertFalse(manager.handleKey(82, KeyEvent.RELEASE, false));
        assertFalse(manager.handleKey(82, KeyEvent.REPEAT, false));
        assertTrue(manager.handleKey(82, KeyEvent.PRESS, false));
        assertTrue(cheaty.isEnabled());
        assertTrue(manager.handleKey(82, KeyEvent.PRESS, false));
        assertFalse(cheaty.isEnabled());
        assertFalse(manager.handleKey(-1, KeyEvent.PRESS, false), "unbound never matches");
    }

    @Test
    void lookup() {
        assertSame(cheaty, manager.byName("cheaty").orElseThrow());
        assertSame(cheaty, manager.byName("CHEATY").orElseThrow());
        assertTrue(manager.byName("nothing").isEmpty());
        assertEquals(List.of(cheaty), manager.byCategory(Category.COMBAT));
        assertEquals(2, manager.all().size());
        assertThrows(IllegalArgumentException.class, () -> manager.get(Broken.class));
    }

    @Test
    void registrationValidation() {
        assertThrows(IllegalStateException.class, () -> manager.registerAll(List.of(NoInfo.class)));
        assertThrows(IllegalStateException.class, () -> manager.registerAll(List.of(BadName.class)));
        assertThrows(IllegalStateException.class, () -> manager.registerAll(List.of(SameName.class)));
        assertThrows(IllegalStateException.class, () -> manager.registerAll(List.of(Cheaty.class)));
    }

    @Test
    void quietDisableForIntentionalDisconnect() {
        singleplayer();
        cheaty.setEnabled(true);
        int before = ctx.notes.size();
        assertEquals(1, manager.disableCheats(false));
        assertFalse(cheaty.isEnabled());
        assertEquals(before, ctx.notes.size(), "no warning when leaving on purpose");
        ctx.probe.inWorld = false;
        ctx.gate.refresh();
        assertEquals(before, ctx.notes.size(), "gate transition finds nothing left to disable");
    }

    @Module.Info(name = "Opener", description = "action", category = Category.CLIENT, cheat = false, toggleable = false)
    static final class Opener extends Module {
        int activations;
        @Override protected void onActivate() { activations++; }
    }

    @Test
    void actionModulesActivateButNeverStayOn() {
        Opener o = manager.register(new Opener());
        int notes = ctx.notes.size();
        assertTrue(o.setEnabled(true));
        assertTrue(o.toggle());
        assertEquals(2, o.activations);
        assertFalse(o.isEnabled());
        assertFalse(o.setEnabled(false));
        assertEquals(notes, ctx.notes.size(), "no toggle notifications for actions");
    }

    @Test
    void panicDisablesEverything() {
        singleplayer();
        cheaty.setEnabled(true);
        visual.setEnabled(true);
        assertEquals(2, manager.disableAll());
        assertTrue(manager.enabled().isEmpty());
    }

    @Test
    void unavailableModulesRefuseToEnableAndSayWhy() {
        Needy needy = manager.register(new Needy());
        assertFalse(needy.setEnabled(true));
        assertFalse(needy.isEnabled());
        assertEquals(0, needy.enables);
        assertFalse(ctx.bus.isRegistered(needy));
        assertEquals("WARNING:Needy can't run: a renderer it can't hook", ctx.notes.get(ctx.notes.size() - 1));
        assertEquals("can't run: a renderer it can't hook", needy.enableBlocker());
        assertTrue(cheaty.enableBlocker().startsWith("is locked here"), "cheats are gated before anything else");
        needy.missing = null;
        assertNull(needy.enableBlocker());
        assertTrue(needy.setEnabled(true));
        assertEquals(1, needy.enables);
    }
}
