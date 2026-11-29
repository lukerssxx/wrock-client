package wrock.module;

import wrock.event.events.KeyEvent;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Owns every module.
 *
 * <p>Modules come from an <b>explicit list of classes</b> ({@link Modules#ALL}). Each is
 * instantiated reflectively through its no-arg constructor, and its {@link Module.Info} is read
 * at that point. There is no classpath scanning at runtime, so startup cost is predictable and
 * a module can't appear by accident.</p>
 *
 * <p>Also handles keybind dispatch and per-tick hook calls. Neither allocates: modules live in a
 * fixed array once registration is finished.</p>
 */
public final class ModuleManager {
    private final ModuleContext ctx;
    private final Map<String, Module> byName = new HashMap<>();
    private final Map<Class<? extends Module>, Module> byClass = new LinkedHashMap<>();
    private final Map<Category, List<Module>> byCategory = new EnumMap<>(Category.class);
    private Module[] array = new Module[0];
    private List<Module> all = List.of();

    public ModuleManager(ModuleContext ctx) {
        this.ctx = ctx;
        for (Category c : Category.values()) {
            byCategory.put(c, new ArrayList<>());
        }
        ctx.gate().addListener(status -> {
            if (!status.allowed()) {
                disableCheats();
            }
        });
    }

    /**
     * Instantiates and registers each class, in order.
     *
     * @throws IllegalStateException if a class is abstract, has no no-arg constructor, lacks
     *                               {@link Module.Info}, or reuses a name
     */
    public void registerAll(List<Class<? extends Module>> classes) {
        for (Class<? extends Module> type : classes) {
            register(instantiate(type));
        }
    }

    /** Registers an already-built module (tests, or modules needing constructor args). */
    public <T extends Module> T register(T module) {
        String key = Module.key(module.name());
        if (byName.containsKey(key)) {
            throw new IllegalStateException("Duplicate module name: " + module.name());
        }
        if (byClass.containsKey(module.getClass())) {
            throw new IllegalStateException("Module class registered twice: " + module.getClass().getName());
        }
        module.attach(ctx);
        byName.put(key, module);
        byClass.put(module.getClass(), module);
        byCategory.get(module.category()).add(module);
        Module[] next = new Module[array.length + 1];
        System.arraycopy(array, 0, next, 0, array.length);
        next[array.length] = module;
        array = next;
        all = List.of(array);
        return module;
    }

    private static Module instantiate(Class<? extends Module> type) {
        if (Modifier.isAbstract(type.getModifiers())) {
            throw new IllegalStateException(type.getName() + " is abstract");
        }
        if (type.getAnnotation(Module.Info.class) == null) {
            throw new IllegalStateException(type.getName() + " is missing @Module.Info");
        }
        try {
            Constructor<? extends Module> c = type.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(type.getName() + " needs a no-arg constructor", e);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Constructing " + type.getName() + " failed", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot construct " + type.getName(), e);
        }
    }

    // ---- lookup ----

    /** @return every module in registration order */
    public List<Module> all() { return all; }

    /** @return modules in {@code category}, registration order */
    public List<Module> byCategory(Category category) {
        return Collections.unmodifiableList(byCategory.get(category));
    }

    /** @return the module called {@code name} (case-insensitive, spaces/underscores ignored) */
    public Optional<Module> byName(String name) {
        return Optional.ofNullable(byName.get(Module.key(name)));
    }

    /** @return the registered instance of {@code type} */
    public <T extends Module> T get(Class<T> type) {
        Module m = byClass.get(type);
        if (m == null) {
            throw new IllegalArgumentException(type.getName() + " is not registered");
        }
        return type.cast(m);
    }

    /** @return currently enabled modules. Allocates; for UI and commands, not per frame. */
    public List<Module> enabled() {
        List<Module> out = new ArrayList<>();
        for (Module m : array) {
            if (m.isEnabled()) {
                out.add(m);
            }
        }
        return out;
    }

    // ---- dispatch ----

    /** Runs {@link Module#onTick()} for every enabled module. Call once per client tick in a world. */
    public void tick() {
        for (Module m : array) {
            m.tick();
        }
    }

    /**
     * Toggles modules bound to {@code key}. Only fires on press (not repeat or release), and only
     * when no screen is open, so typing in chat or a GUI never toggles anything.
     *
     * @return whether at least one module was toggled
     */
    public boolean handleKey(int key, int action, boolean screenOpen) {
        if (action != KeyEvent.PRESS || screenOpen || key < 0) {
            return false;
        }
        boolean any = false;
        for (Module m : array) {
            if (m.keybind().key() == key) {
                m.toggle();
                any = true;
            }
        }
        return any;
    }

    /**
     * Force-disables every enabled cheat module and reports it once.
     *
     * @return how many were disabled
     */
    public int disableCheats() {
        return disableCheats(true);
    }

    /**
     * Force-disables every enabled cheat module.
     *
     * @param notify show a warning (gate closed unexpectedly). Leaving a world on purpose passes
     *               false: it's logged, not shown.
     * @return how many were disabled
     */
    public int disableCheats(boolean notify) {
        int n = 0;
        for (Module m : array) {
            if (m.isCheat() && m.isEnabled()) {
                m.forceDisable();
                n++;
            }
        }
        if (n > 0 && !notify) {
            wrock.util.Log.info("Left the world: {} cheat module(s) switched off until the next allowed join", n);
        } else if (n > 0) {
            ctx.notifier().notify(Notifier.Level.WARNING,
                    n + " cheat module" + (n == 1 ? "" : "s") + " disabled (" + ctx.gate().status().label() + ")");
        }
        return n;
    }

    /** Disables every module (the {@code .panic} command). @return how many were disabled */
    public int disableAll() {
        int n = 0;
        for (Module m : array) {
            if (m.isEnabled()) {
                m.forceDisable();
                n++;
            }
        }
        return n;
    }
}
