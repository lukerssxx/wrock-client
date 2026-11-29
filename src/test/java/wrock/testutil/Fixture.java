package wrock.testutil;

import wrock.core.SafetyGate;
import wrock.core.SafetyGateTest;
import wrock.event.EventBus;
import wrock.module.Category;
import wrock.module.Module;
import wrock.module.ModuleContext;
import wrock.module.ModuleManager;
import wrock.module.Notifier;
import wrock.setting.BoolSetting;
import wrock.setting.EnumSetting;
import wrock.setting.MultiSetting;
import wrock.setting.NumberSetting;
import wrock.util.Profiler;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** Shared fake game context and sample modules for unit tests. */
public final class Fixture implements ModuleContext {
    public enum Mode { SINGLE, SWITCH, MULTI }

    @Module.Info(name = "Aura", description = "test cheat", category = Category.COMBAT)
    public static final class Aura extends Module {
        public final NumberSetting range = add(new NumberSetting("Range", "", 3.0, 1.0, 6.0, 0.1));
        public final EnumSetting<Mode> mode = add(new EnumSetting<>("Mode", "", Mode.SINGLE));
        public final BoolSetting walls = add(new BoolSetting("Through walls", "", false));
        public final MultiSetting targets = add(new MultiSetting("Targets", "", List.of("Players", "Mobs", "Animals"), Set.of("Players")));
    }

    @Module.Info(name = "Overlay", description = "test ui", category = Category.CLIENT, cheat = false, defaultEnabled = true)
    public static final class Overlay extends Module {
        public final NumberSetting scale = add(new NumberSetting("Scale", "", 1.0, 0.5, 2.0, 0.25));
    }

    @Module.Info(name = "Glide", description = "second cheat", category = Category.MOVEMENT)
    public static final class Glide extends Module { }

    public final EventBus bus = new EventBus((n, e, t) -> { throw new AssertionError(t); });
    public final SafetyGateTest.FakeProbe probe = new SafetyGateTest.FakeProbe();
    public final SafetyGate gate = new SafetyGate(probe, List.of());
    public final List<String> notes = new ArrayList<>();
    public final Notifier notifier = (level, msg) -> notes.add(level + ":" + msg);
    public final Profiler profiler = new Profiler();
    public final ModuleManager modules;
    public BiConsumer<Module, Boolean> onToggle = (m, e) -> { };

    public Fixture() {
        modules = new ModuleManager(this);
        modules.registerAll(List.of(Aura.class, Overlay.class, Glide.class));
    }

    public Aura aura() { return modules.get(Aura.class); }
    public Overlay overlay() { return modules.get(Overlay.class); }
    public Glide glide() { return modules.get(Glide.class); }

    /** Puts the fake client in singleplayer (cheats allowed). */
    public void singleplayer() {
        probe.inWorld = true;
        probe.hosting = true;
        gate.refresh();
    }

    /** Puts the fake client in the main menu (cheats locked). */
    public void menu() {
        probe.inWorld = false;
        probe.hosting = false;
        gate.refresh();
    }

    @Override public EventBus bus() { return bus; }
    @Override public SafetyGate gate() { return gate; }
    @Override public Notifier notifier() { return notifier; }
    @Override public Profiler profiler() { return profiler; }
    @Override public void moduleToggled(Module module, boolean enabled) { onToggle.accept(module, enabled); }
}
