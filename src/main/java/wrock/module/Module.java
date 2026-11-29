package wrock.module;

import wrock.setting.KeybindSetting;
import wrock.setting.Setting;
import wrock.util.Log;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Base class for every feature.
 *
 * <h2>Lifecycle</h2>
 * <ol>
 *   <li>{@link ModuleManager} creates the module through its no-arg constructor and calls
 *   {@link #attach}.</li>
 *   <li>{@link #setEnabled setEnabled(true)} asks {@link wrock.core.SafetyGate#allows} first.
 *   A cheat module is refused (and the user told why) unless the gate allows it. Then the module
 *   is registered on the event bus and {@link #onEnable()} runs.</li>
 *   <li>While enabled, {@link #onTick()} runs once per client tick (start of tick, in a world),
 *   and any {@code @Subscribe} methods receive events.</li>
 *   <li>{@link #setEnabled setEnabled(false)} unregisters it and runs {@link #onDisable()}. The
 *   gate can force this at any time via {@link #forceDisable}.</li>
 * </ol>
 * <p>Every hook runs inside a profiler scope named after the module. A hook that throws
 * disables its module instead of crashing the tick.</p>
 *
 * <p>Subclasses declare metadata with {@link Info} and settings with {@link #add}.</p>
 */
public abstract class Module {

    /** Module metadata. Required on every concrete module class. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.TYPE)
    public @interface Info {
        /** Unique display name, e.g. {@code "LightESP"}. No spaces. */
        String name();

        /** One-line description for the GUI and {@code .help}. */
        String description();

        Category category();

        /**
         * Whether this module gives a gameplay advantage. Cheat modules only run where
         * {@link wrock.core.SafetyGate} allows. UI and performance modules set this to false.
         */
        boolean cheat() default true;

        /** Default GLFW key; unbound unless set. */
        int key() default KeybindSetting.UNBOUND;

        /** Hidden from the arraylist HUD (still listed in the GUI). */
        boolean hidden() default false;

        /** On in a fresh profile. Only allowed for non-cheat modules (UI). */
        boolean defaultEnabled() default false;

        /**
         * False for action modules (ClickGUI, HUD editor): enabling runs {@link #onActivate()}
         * and the module never stays on, is never notified as toggled, and is never saved as on.
         */
        boolean toggleable() default true;
    }

    private final String name;
    private final String description;
    private final Category category;
    private final boolean cheat;
    private final boolean hidden;
    private final boolean defaultEnabled;
    private final boolean toggleable;
    private final String profilerName;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final List<Setting<?>> settingsView = Collections.unmodifiableList(settings);
    private final KeybindSetting keybind;

    private ModuleContext ctx;
    private boolean enabled;

    protected Module() {
        Info info = getClass().getAnnotation(Info.class);
        if (info == null) {
            throw new IllegalStateException(getClass().getName() + " is missing @Module.Info");
        }
        if (info.name().isBlank() || info.name().chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalStateException(getClass().getName() + ": module name must be non-empty with no spaces");
        }
        this.name = info.name();
        this.description = info.description();
        this.category = info.category();
        this.cheat = info.cheat();
        this.hidden = info.hidden();
        this.defaultEnabled = info.defaultEnabled();
        this.toggleable = info.toggleable();
        if (defaultEnabled && cheat) {
            throw new IllegalStateException(name + ": cheat modules can't be enabled by default");
        }
        this.profilerName = "module." + name;
        this.keybind = add(new KeybindSetting("Keybind", "Key that toggles " + name, info.key()));
    }

    /** Called once by {@link ModuleManager}. */
    final void attach(ModuleContext ctx) {
        if (this.ctx != null) {
            throw new IllegalStateException(name + " is already attached");
        }
        this.ctx = ctx;
    }

    /**
     * Declares a setting. Call from the subclass constructor or field initializers.
     *
     * @throws IllegalArgumentException if another setting already has this name
     */
    protected final <S extends Setting<?>> S add(S setting) {
        for (Setting<?> s : settings) {
            if (s.name().equalsIgnoreCase(setting.name())) {
                throw new IllegalArgumentException(name + ": duplicate setting '" + setting.name() + "'");
            }
        }
        settings.add(setting);
        return setting;
    }

    // ---- hooks ----

    /** Action modules ({@code toggleable = false}): runs when the module is "turned on". */
    protected void onActivate() {
    }

    /** Called after the module was enabled and registered on the bus. */
    /**
     * @return what would stop {@link #setEnabled}(true) right now, as a phrase after the module
     *         name ("locked here (...)" or "can't run: ..."), or null if nothing would
     */
    public final String enableBlocker() {
        requireAttached();
        if (!ctx.gate().allows(cheat)) {
            return "is locked here (cheat modules only work in singleplayer, your LAN world, or whitelisted servers)";
        }
        String unavailable = unavailableReason();
        return unavailable == null ? null : "can't run: " + unavailable;
    }

    /**
     * @return why this module can't run in the current setup (shown to the user, and the module
     *         stays off), or null if it can. Checked after the safety gate on every enable.
     */
    protected String unavailableReason() {
        return null;
    }

    protected void onEnable() {
    }

    /** Called after the module was disabled and unregistered. */
    protected void onDisable() {
    }

    /** Called at the start of every client tick while enabled and in a world. */
    protected void onTick() {
    }

    /** @return extra text for the arraylist HUD (usually the mode), or null */
    public String suffix() {
        return null;
    }

    // ---- state ----

    /**
     * Turns the module on or off.
     *
     * @return whether the state changed. Enabling a cheat module the gate doesn't allow
     *         returns false and tells the user why.
     */
    public final boolean setEnabled(boolean enable) {
        requireAttached();
        if (!toggleable) {
            if (!enable) {
                return false;
            }
            if (!ctx.gate().allows(cheat)) {
                ctx.notifier().notify(Notifier.Level.WARNING, name + " is locked (" + ctx.gate().status().label() + ")");
                return false;
            }
            onActivate();
            return true;
        }
        if (enable == enabled) {
            return false;
        }
        if (enable) {
            if (!ctx.gate().allows(cheat)) {
                ctx.notifier().notify(Notifier.Level.WARNING,
                        name + " is locked (" + ctx.gate().status().label() + ")");
                return false;
            }
            String unavailable = unavailableReason();
            if (unavailable != null) {
                ctx.notifier().notify(Notifier.Level.WARNING, name + " can't run: " + unavailable);
                return false;
            }
            enabled = true;
            ctx.bus().register(this);
            if (!runHook(Hook.ENABLE)) {
                return false;
            }
            ctx.notifier().toggled(this, true);
        } else {
            disableInternal();
            ctx.notifier().toggled(this, false);
        }
        ctx.moduleToggled(this, enable);
        return true;
    }

    /** Flips the module's state. */
    public final boolean toggle() {
        return setEnabled(!enabled);
    }

    /**
     * Turns the module off without the usual toggle notification and without counting as a
     * user choice: the config still remembers the module as wanted, so it comes back on the next
     * allowed join. Used by the safety gate and disconnects; the caller reports once for all.
     */
    public final void forceDisable() {
        requireAttached();
        if (enabled) {
            disableInternal();
        }
    }

    private void disableInternal() {
        enabled = false;
        ctx.bus().unregister(this);
        runHook(Hook.DISABLE);
    }

    /** Runs {@link #onTick()} in a profiler scope. Called by {@link ModuleManager}. */
    final void tick() {
        if (enabled) {
            runHook(Hook.TICK);
        }
    }

    private enum Hook { ENABLE, DISABLE, TICK }

    /** @return false if the hook threw (the module has then been disabled) */
    private boolean runHook(Hook hook) {
        ctx.profiler().push(profilerName);
        try {
            switch (hook) {
                case ENABLE -> onEnable();
                case DISABLE -> onDisable();
                case TICK -> onTick();
            }
            return true;
        } catch (Throwable t) {
            Log.error("Module {} threw in {}; disabling it", name, hook, t);
            if (hook != Hook.DISABLE && enabled) {
                enabled = false;
                ctx.bus().unregister(this);
                try {
                    onDisable();
                } catch (Throwable inner) {
                    Log.error("Module {} also threw in onDisable", name, inner);
                }
            }
            ctx.notifier().notify(Notifier.Level.ERROR, name + " crashed and was disabled (see log)");
            return false;
        } finally {
            ctx.profiler().pop();
        }
    }

    private void requireAttached() {
        if (ctx == null) {
            throw new IllegalStateException(name + " is not registered with a ModuleManager");
        }
    }

    // ---- accessors ----

    public final String name() { return name; }
    public final String description() { return description; }
    public final Category category() { return category; }
    public final boolean isCheat() { return cheat; }
    public final boolean isHidden() { return hidden; }
    public final boolean isDefaultEnabled() { return defaultEnabled; }
    public final boolean isToggleable() { return toggleable; }
    public final boolean isEnabled() { return enabled; }
    public final KeybindSetting keybind() { return keybind; }

    /** @return the services this module was attached with */
    protected final ModuleContext context() {
        requireAttached();
        return ctx;
    }

    /** @return every setting, keybind first, in declaration order */
    public final List<Setting<?>> settings() { return settingsView; }

    /** @return the setting called {@code settingName} (case-insensitive, spaces ignored) */
    public final Optional<Setting<?>> setting(String settingName) {
        String want = key(settingName);
        for (Setting<?> s : settings) {
            if (key(s.name()).equals(want)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    static String key(String s) {
        return s.replace(" ", "").replace("_", "").toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() { return name; }
}
