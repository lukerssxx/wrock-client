package wrock.core;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import wrock.command.CommandManager;
import wrock.command.CommandServices;
import wrock.command.CommandSource;
import wrock.config.ConfigManager;
import wrock.config.SafetyConfig;
import wrock.config.WhitelistEditor;
import wrock.core.inventory.InventoryManager;
import wrock.core.inventory.MinecraftInventoryExecutor;
import wrock.core.rotation.PlayerRotationBridge;
import wrock.core.rotation.RotationManager;
import wrock.core.social.FriendManager;
import wrock.core.social.MacroManager;
import wrock.core.social.WaypointManager;
import wrock.core.target.MinecraftTargetSource;
import wrock.core.target.TargetManager;
import wrock.event.EventBus;
import wrock.event.Priority;
import wrock.event.events.ChatEvent;
import wrock.event.events.KeyEvent;
import wrock.event.events.PlayerUpdateEvent;
import wrock.event.events.Render2DEvent;
import wrock.event.events.TickEvent;
import wrock.event.events.WorldChangeEvent;
import wrock.module.Module;
import wrock.module.ModuleContext;
import wrock.module.ModuleManager;
import wrock.module.Modules;
import wrock.module.Notifier;
import wrock.ui.ChatCommandSource;
import wrock.ui.SafetyWarningScreen;
import wrock.util.Log;
import wrock.util.Profiler;

import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Client entrypoint and service root. Creates every service and connects game callbacks to
 * Wrock events:
 *
 * <table>
 *   <tr><th>Source</th><th>Wrock event / action</th></tr>
 *   <tr><td>{@code ClientTickEvents.START_CLIENT_TICK}</td><td>gate refresh, {@link TickEvent.Pre}, restore wanted modules, module ticks, inventory queue</td></tr>
 *   <tr><td>{@code ClientTickEvents.END_CLIENT_TICK}</td><td>{@link TickEvent.Post}, debounced config save, pending warning screen</td></tr>
 *   <tr><td>{@code ClientPlayConnectionEvents.JOIN}</td><td>gate check; queue warning if blocked</td></tr>
 *   <tr><td>{@code ClientLifecycleEvents.CLIENT_STOPPING}</td><td>synchronous config flush</td></tr>
 *   <tr><td>{@code HudElementRegistry} (after misc overlays)</td><td>{@code WorldOverlay2DEvent}</td></tr>
 *   <tr><td>{@code HudElementRegistry} (last layer)</td><td>{@link Render2DEvent}</td></tr>
 *   <tr><td>{@code KeyboardHandlerMixin}</td><td>{@link KeyEvent}: keybinds and macros</td></tr>
 *   <tr><td>{@code ClientPacketListenerMixin}</td><td>{@link ChatEvent.Send}: {@code .} commands; server rotation sync</td></tr>
 *   <tr><td>{@code LocalPlayerMixin}</td><td>{@link PlayerUpdateEvent}, RotationManager</td></tr>
 *   <tr><td>{@code MinecraftMixin}</td><td>{@link WorldChangeEvent}, cheat shutdown on disconnect</td></tr>
 * </table>
 */
public final class WrockClient implements ClientModInitializer, ModuleContext {
    public static final String MOD_ID = "wrock";
    public static final String VERSION = FabricLoader.getInstance().getModContainer(MOD_ID)
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev");

    private static volatile WrockClient instance;

    private EventBus bus;
    private SafetyGate gate;
    private MinecraftConnectionProbe probe;
    private Profiler profiler;
    private NotificationManager notifications;
    private ModuleManager modules;
    private SafetyConfig safetyConfig;
    private ConfigManager config;
    private ExecutorService io;
    private RotationManager rotations;
    private PlayerRotationBridge rotationBridge;
    private final wrock.core.rotation.CameraSmoother cameraSmoother = new wrock.core.rotation.CameraSmoother();
    private TargetManager targets;
    private MinecraftTargetSource targetSource;
    private InventoryManager inventory;
    private FriendManager friends;
    private WaypointManager waypoints;
    private MacroManager macros;
    private final wrock.ui.GuiStateStore guiState = new wrock.ui.GuiStateStore();
    private final wrock.ui.hud.HudManager hud = new wrock.ui.hud.HudManager(guiState);
    private final TpsTracker tps = new TpsTracker();
    private final CombatTracker combat = new CombatTracker();
    private final wrock.render.Render3D render3d = new wrock.render.Render3D();
    private wrock.scan.ScanService scans;
    private CommandManager commands;
    private final CommandSource chatSource = new ChatCommandSource();
    private boolean warningPending;
    private final java.util.ArrayDeque<Runnable> nextTick = new java.util.ArrayDeque<>();
    private boolean restorePending;

    /** @return the initialized client */
    public static WrockClient get() {
        WrockClient c = instance;
        if (c == null) {
            throw new IllegalStateException("Wrock Client is not initialized yet");
        }
        return c;
    }

    /** @return whether {@link #onInitializeClient()} has finished; mixins check this first */
    public static boolean isReady() {
        return instance != null;
    }

    @Override
    public void onInitializeClient() {
        long start = System.nanoTime();
        Path configDir = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);

        bus = new EventBus((listener, event, error) ->
                Log.error("Listener {} threw on {}", listener, event.getClass().getSimpleName(), error));
        profiler = new Profiler();
        // Every module listener is timed as "module.<Name> · <Event>" (tick hooks time themselves).
        bus.setProfiler(profiler, o -> o instanceof wrock.module.Module m ? "module." + m.name() : null);
        notifications = new NotificationManager();
        safetyConfig = SafetyConfig.load(configDir);
        probe = new MinecraftConnectionProbe();
        gate = new SafetyGate(probe, safetyConfig.whitelist());
        rotations = new RotationManager();
        rotationBridge = new PlayerRotationBridge(rotations, cameraSmoother, bus);
        friends = new FriendManager();
        waypoints = new WaypointManager();
        macros = new MacroManager();
        targets = new TargetManager();
        targetSource = new MinecraftTargetSource(rotations, friends);
        inventory = new InventoryManager(new MinecraftInventoryExecutor());
        modules = new ModuleManager(this);
        modules.registerAll(Modules.ALL);

        io = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "Wrock-Config-IO");
            t.setDaemon(true);
            return t;
        });
        config = new ConfigManager(configDir, modules, notifications, io, System::currentTimeMillis, gate::isAllowed);
        config.addStore(friends);
        config.addStore(waypoints);
        config.addStore(macros);
        config.addStore(guiState);
        commands = new CommandManager(new CommandServices(modules, config, friends, macros, waypoints,
                new WhitelistEditor(safetyConfig, gate, config), new MinecraftEnvironment(gate), this::panic));

        registerHudElements();
        bus.register(combat);
        scans = new wrock.scan.ScanService(bus);
        commands.register(new CommandManager.CommandInfo("bases", "bases", "Opens BaseFinder's ranked chunk list", java.util.List.of()),
                com.mojang.brigadier.builder.LiteralArgumentBuilder.<CommandSource>literal("bases").executes(c -> {
                    runNextTick(() -> Minecraft.getInstance().setScreen(new wrock.ui.screens.BaseFinderScreen()));
                    return 1;
                }));
        commands.register(new CommandManager.CommandInfo("profiler", "profiler",
                        "Opens the profiler: time per module hook, flags anything over 1 ms", java.util.List.of()),
                com.mojang.brigadier.builder.LiteralArgumentBuilder.<CommandSource>literal("profiler").executes(c -> {
                    runNextTick(() -> Minecraft.getInstance().setScreen(new wrock.ui.screens.ProfilerScreen()));
                    return 1;
                }));
        registerListeners();
        // Modules' setting listeners may call WrockClient.get() while the profile loads.
        instance = this;
        config.load();
        hud.load();

        Log.info("Wrock Client {} ready: {} modules, {} commands, profile '{}', {} whitelisted servers, {} ms",
                VERSION, modules.all().size(), commands.commands().size(), config.activeProfile(),
                gate.whitelist().size(), (System.nanoTime() - start) / 1_000_000);
    }

    /** Wraps vanilla HUD elements so NoRender can hide them (Fabric's supported replacement API). */
    private void registerNoRenderHud() {
        var nr = wrock.module.render.NoRender.class;
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.replaceElement(
                net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.MISC_OVERLAYS, orig -> (g, d) -> {
                    if (!modules.get(nr).overlays()) {
                        orig.render(g, d);
                    }
                });
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.replaceElement(
                net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.BOSS_BAR, orig -> (g, d) -> {
                    if (!modules.get(nr).bossBar()) {
                        orig.render(g, d);
                    }
                });
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.replaceElement(
                net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.SCOREBOARD, orig -> (g, d) -> {
                    if (!modules.get(nr).scoreboard()) {
                        orig.render(g, d);
                    }
                });
    }

    private void registerHudElements() {
        hud.register(new wrock.ui.hud.elements.WatermarkElement());
        hud.register(new wrock.ui.hud.elements.ArrayListElement());
        hud.register(new wrock.ui.hud.elements.InfoElement());
        hud.register(new wrock.ui.hud.elements.CoordinatesElement());
        hud.register(new wrock.ui.hud.elements.ArmorElement());
        hud.register(new wrock.ui.hud.elements.InventoryElement());
        hud.register(new wrock.ui.hud.elements.PotionsElement());
        hud.register(new wrock.ui.hud.elements.KeybindsElement());
        hud.register(new wrock.ui.hud.elements.NotificationsElement());
        hud.register(new wrock.ui.hud.elements.RadarElement());
        hud.register(new wrock.ui.hud.elements.MinimapElement());
        hud.register(new wrock.ui.hud.elements.TargetInfoElement());
        hud.register(new wrock.ui.hud.elements.ComboElement());
        hud.register(new wrock.ui.hud.elements.DamageNumbersElement());
    }

    private void registerListeners() {
        bus.subscribe(KeyEvent.class, Priority.LOW, e -> {
            boolean screenOpen = Minecraft.getInstance().screen != null;
            modules.handleKey(e.key(), e.action(), screenOpen);
            macros.handleKey(e.key(), e.action(), screenOpen, macroRunner);
        });
        bus.subscribe(ChatEvent.Send.class, Priority.HIGHEST, e -> {
            if (CommandManager.isCommand(e.message())) {
                e.cancel();
                commands.execute(e.message().substring(CommandManager.PREFIX.length()), chatSource);
            }
        });

        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            gate.refresh();
            bus.post(TickEvent.Pre.INSTANCE);
            if (mc.player != null && mc.level != null) {
                if (restorePending && mc.screen == null && gate.isAllowed()) {
                    restorePending = false;
                    config.restoreWantedModules();
                }
                modules.tick();
                inventory.tick();
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            bus.post(TickEvent.Post.INSTANCE);
            for (int n = nextTick.size(); n > 0; n--) {
                nextTick.poll().run();
            }
            config.tick();
            showPendingWarning(mc);
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> {
            SafetyGate.Status status = gate.refresh();
            warningPending = status == SafetyGate.Status.BLOCKED;
            restorePending = status.allowed();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            config.flushNow();
            io.shutdown();
            try {
                io.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        // Fallback overlay hook for renderers that replace vanilla terrain drawing (Sodium):
        // only used when the primary hook (ChunkSectionsToRenderMixin) hasn't fired recently.
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BEFORE_TRANSLUCENT.register(ctx -> {
            if (wrock.render.Projection.frame() - lastPrimaryOverlayFrame > 2) {
                renderWorldOverlays(false);
            }
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_LOAD.register((entity, level) ->
                bus.post(new wrock.event.events.EntityAddEvent(entity)));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) ->
                bus.post(new wrock.event.events.EntityRemoveEvent(entity)));
        registerNoRenderHud();
        // World-anchored labels sit under every HUD layer (vanilla's and ours).
        HudElementRegistry.attachElementAfter(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.MISC_OVERLAYS,
                Identifier.fromNamespaceAndPath(MOD_ID, "world_overlay"), (graphics, delta) -> {
                    if (bus.hasListeners(wrock.event.events.WorldOverlay2DEvent.class)) {
                        bus.post(wrock.event.events.WorldOverlay2DEvent.of(graphics, delta.getGameTimeDeltaPartialTick(false)));
                    }
                });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"), (graphics, delta) ->
                bus.post(Render2DEvent.of(graphics, delta.getGameTimeDeltaPartialTick(false))));
    }

    private final MacroManager.Runner macroRunner = new MacroManager.Runner() {
        @Override
        public void clientCommand(String withoutPrefix) {
            commands.execute(withoutPrefix, chatSource);
        }

        @Override
        public void serverCommand(String withoutSlash) {
            LocalPlayer p = Minecraft.getInstance().player;
            if (p != null) {
                p.connection.sendCommand(withoutSlash);
            }
        }

        @Override
        public void chat(String message) {
            LocalPlayer p = Minecraft.getInstance().player;
            if (p != null) {
                p.connection.sendChat(message);
            }
        }
    };

    /**
     * Shows the lock screen once the join has settled (no loading screen up). Showing it during
     * JOIN would be replaced by the level-loading screen.
     */
    private void showPendingWarning(Minecraft mc) {
        if (!warningPending || mc.player == null || mc.screen != null) {
            return;
        }
        warningPending = false;
        if (gate.status() == SafetyGate.Status.BLOCKED) {
            mc.setScreen(new SafetyWarningScreen(gate.currentAddress(), safetyConfig.file().toString()));
        }
    }

    /**
     * Runs {@code task} at the end of the next client tick (client thread). Used to open screens
     * from places where the current screen is still about to close, e.g. a chat command.
     */
    public void runNextTick(Runnable task) {
        nextTick.add(task);
    }

    /** {@code .panic}: everything off, nothing remembered, rotations/inventory cleared, screens closed. */
    private void panic() {
        modules.disableAll();
        config.clearWanted();
        rotations.reset();
        cameraSmoother.reset();
        inventory.clear();
        Minecraft.getInstance().setScreen(null);
    }

    // ---- mixin entry points ----

    private long lastPrimaryOverlayFrame = -100;
    private long lastOverlayFrame = -1;

    /**
     * Draws all world overlays for this frame (posts {@link wrock.event.events.Render3DEvent}).
     * Must run inside the main frame pass. Called by {@code ChunkSectionsToRenderMixin} (primary)
     * or the Fabric BEFORE_TRANSLUCENT fallback; at most once per frame.
     */
    public void renderWorldOverlays(boolean primary) {
        long frame = wrock.render.Projection.frame();
        if (primary) {
            lastPrimaryOverlayFrame = frame;
        }
        if (frame == lastOverlayFrame || !wrock.render.Projection.isValid()
                || !bus.hasListeners(wrock.event.events.Render3DEvent.class)) {
            return;
        }
        lastOverlayFrame = frame;
        profiler.push("overlay pass (all 3D modules)");
        try {
            render3d.begin(wrock.render.Projection.camX(), wrock.render.Projection.camY(), wrock.render.Projection.camZ());
            bus.post(wrock.event.events.Render3DEvent.of(render3d, wrock.render.Projection.partialTick()));
            render3d.end();
        } finally {
            profiler.pop();
        }
    }

    /** Called by {@code MinecraftMixin} at the start of {@code Minecraft.setLevel}. */
    public void onLevelChange(ClientLevel level) {
        probe.setLeaving(false);
        tps.reset();
        combat.reset();
        rotations.reset();
        cameraSmoother.reset();
        inventory.clear();
        bus.post(new WorldChangeEvent(level));
    }

    /** Called by {@code MinecraftMixin} at the start of {@code Minecraft.disconnect}. */
    public void onDisconnect() {
        probe.setLeaving(true);
        warningPending = false;
        restorePending = false;
        // Quietly, before the gate refresh, so leaving on purpose doesn't raise a warning.
        modules.disableCheats(false);
        rotations.reset();
        cameraSmoother.reset();
        inventory.clear();
        gate.refresh();
        wrock.render.Projection.invalidate();
        bus.post(new WorldChangeEvent(null));
    }

    /** Called by {@code LocalPlayerMixin} at the start of {@code sendPosition}. */
    public void beforeSendPosition(LocalPlayer player) {
        bus.post(PlayerUpdateEvent.Pre.INSTANCE);
        rotationBridge.beforeSend(player);
    }

    /** Called by {@code LocalPlayerMixin} at the end of {@code sendPosition}. */
    public void afterSendPosition(LocalPlayer player) {
        rotationBridge.afterSend(player);
        bus.post(PlayerUpdateEvent.Post.INSTANCE);
    }

    /** Called by {@code ClientPacketListenerMixin} after the server set our rotation. */
    public void onServerRotation() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            rotations.onServerRotation(p.getYRot(), p.getXRot());
            cameraSmoother.reset();
        }
    }

    /** Called by {@code MouseHandlerMixin} once per frame, after the mouse turned the camera. */
    public void onCameraFrame() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            rotationBridge.onFrame(p);
        }
    }

    // ---- ModuleContext ----

    @Override public EventBus bus() { return bus; }
    @Override public SafetyGate gate() { return gate; }
    @Override public Notifier notifier() { return notifications; }
    @Override public Profiler profiler() { return profiler; }

    @Override
    public void moduleToggled(Module module, boolean enabled) {
        if (config != null) {
            config.onModuleToggled(module, enabled);
        }
    }

    // ---- services ----

    public ModuleManager modules() { return modules; }
    public SafetyConfig safetyConfig() { return safetyConfig; }
    public NotificationManager notifications() { return notifications; }
    public ConfigManager config() { return config; }
    public CommandManager commands() { return commands; }
    public CommandSource chatSource() { return chatSource; }
    public RotationManager rotations() { return rotations; }
    public TargetManager targets() { return targets; }
    /** Call {@link MinecraftTargetSource#prepare()} before querying. */
    public MinecraftTargetSource targetSource() { return targetSource; }
    public InventoryManager inventory() { return inventory; }
    public FriendManager friends() { return friends; }
    public WaypointManager waypoints() { return waypoints; }
    public MacroManager macros() { return macros; }
    public wrock.ui.GuiStateStore guiState() { return guiState; }
    public wrock.ui.hud.HudManager hud() { return hud; }
    public TpsTracker tps() { return tps; }
    public CombatTracker combat() { return combat; }
    public wrock.render.Render3D render3d() { return render3d; }
    public wrock.scan.ScanService scans() { return scans; }
}
