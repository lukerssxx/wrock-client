# Architecture

Wrock Client is a client-only Fabric mod for Minecraft 1.21.11 (official Mojang mappings,
Java 21). Three rules shape the code:

1. **Mixins stay thin.** They fire events or expose accessors; logic lives in modules and
   services (see `MIXINS.md` for every hook and why).
2. **One owner per shared resource.** Rotation (`RotationManager`), inventory clicks
   (`InventoryManager`), targets (`TargetManager`), whether cheats may run (`SafetyGate`).
3. **Never block the game.** Chunk scanning and config IO run on their own threads; render
   paths don't allocate per frame and batch into one draw per layer.

## Components

```mermaid
flowchart LR
    subgraph MC["Minecraft + Fabric API"]
        Vanilla["Game, renderer, network"]
        FAPI["Fabric events: ticks, chunks, entities, HUD layers"]
    end

    Mixins["Mixins (thin hooks)"]
    Bus["EventBus<br/>typed, prioritized,<br/>zero-allocation post"]

    Vanilla --> Mixins --> Bus
    FAPI --> Bus

    subgraph Core["wrock.core"]
        Gate["SafetyGate"]
        Rot["RotationManager<br/>+ CameraSmoother"]
        Targets["TargetManager"]
        Inv["InventoryManager"]
        Social["Friends, Waypoints, Macros"]
        Notes["NotificationManager"]
        Prof["Profiler"]
    end

    subgraph Modules["wrock.module"]
        MM["ModuleManager"]
        Mods["Client, Render, Movement,<br/>Performance modules"]
    end

    Bus --> Mods
    MM --> Mods
    Mods -->|"enable checks"| Gate
    Mods --> Rot
    Mods --> Targets
    Mods --> Inv
    Mods --> Social
    Mods --> Notes
    Bus -->|"times each listener"| Prof

    subgraph Scan["wrock.scan (worker thread)"]
        Scanner["ChunkScanner"]
    end
    Mods -->|"register channels"| Scanner

    subgraph Render["wrock.render"]
        R3D["Render3D<br/>4 batches, 1 draw each"]
        R2D["Renderer2D + FontRenderer"]
        Proj["Projection"]
    end
    Mods --> R3D
    Mods --> R2D
    Mods --> Proj

    subgraph UI["wrock.ui"]
        Click["ClickGUI"]
        Hud["HUD + editor"]
        Screens["Menu, BaseFinder,<br/>Profiler screens"]
    end
    Hud --> R2D
    Click --> MM

    Cmd["CommandManager<br/>(. commands, Brigadier)"] --> MM
    Cfg["ConfigManager<br/>profiles, migrations,<br/>atomic async writes"] --> MM
```

| Package | Contents |
|---|---|
| `wrock.core` | `WrockClient` (entrypoint, wiring, tick and frame dispatch), `SafetyGate`, rotation, targeting, inventory, social stores, notifications, TPS and combat trackers. `core.combat` holds aim and explosion-damage math (unit-tested, not used by any module in this build). |
| `wrock.event` | `EventBus`, `Subscribe`, priorities, and the event types in `event.events`. |
| `wrock.module` | `Module` (metadata via `@Info`, settings, safety gate and profiling built into enable/tick), `ModuleManager`, and the modules by category. |
| `wrock.setting` | Typed settings (bool, number, enum, multi, color, keybind, string, block and item lists) with change listeners, visibility rules, JSON and command parsing. |
| `wrock.config` | Versioned profiles (`schemaVersion` 2, v1 migration), debounced atomic writes, safety whitelist. |
| `wrock.command` | `.` command framework on Brigadier with tab completion. |
| `wrock.render` | `Render3D` (world overlays), `Renderer2D` (rounded shapes, scissor stack), `FontRenderer` (Inter TTF), `Projection`, `Animation`, `IrisCompat`. |
| `wrock.scan` | `ChunkScanner` and the pure scan functions (lights, block matches, base scoring). |
| `wrock.ui` | ClickGUI, HUD and its 13 elements, HUD editor, main menu, mods screen, BaseFinder and profiler screens. |
| `wrock.mixin` | Hooks into Minecraft classes (documented in `MIXINS.md`). |
| `wrock.util` | `Profiler`, `Easing`, `TrajectorySim`, `HoleScan`, logging. |

## Safety gate

Every cheat module goes through one check, in `Module.setEnabled`, so there is no way to turn
one on that skips it.

```mermaid
stateDiagram-v2
    [*] --> Menu
    Menu --> Allowed: singleplayer, or hosting a LAN world
    Menu --> Allowed: server address on the whitelist (safety.json)
    Menu --> Locked: any other server
    Allowed --> Menu: disconnect (cheats switched off first)
    Locked --> Menu: disconnect
    Locked: Locked<br/>warning screen once<br/>every cheat module force-disabled
    Allowed: Allowed<br/>"wanted" cheat modules come back after 1 s
```

UI and visual-only modules (`cheat = false`: HUD, ClickGUI, Zoom, NoRender, Performance...)
ignore the gate. A module can also be unavailable for a technical reason
(`Module.unavailableReason`, e.g. Xray under Sodium): it then refuses to enable and says why.

## One client tick

```mermaid
sequenceDiagram
    participant MC as Minecraft
    participant W as WrockClient
    participant Bus as EventBus
    participant M as Modules
    participant RM as RotationManager
    participant P as LocalPlayer.sendPosition

    MC->>W: START_CLIENT_TICK (Fabric)
    W->>W: SafetyGate.refresh()
    W->>Bus: TickEvent.Pre
    W->>M: onTick() for enabled modules (each profiled)
    W->>W: InventoryManager.tick() (one queued click batch)
    MC->>P: player tick sends the movement packet
    P->>RM: HEAD: update(), choose the rotation to send
    Note over P,RM: silent: swap the rotation in for the packet<br/>client: hand the turn to CameraSmoother
    P->>P: TAIL: restore the camera rotation
    MC->>W: END_CLIENT_TICK
    W->>Bus: TickEvent.Post
    W->>W: debounced config save (Config-IO thread)
```

## One frame

```mermaid
sequenceDiagram
    participant MC as Minecraft
    participant LR as LevelRenderer
    participant W as WrockClient
    participant R as Render3D
    participant H as HUD layers

    MC->>W: MouseHandler.handleAccumulatedMovement TAIL: CameraSmoother applies this frame's share
    MC->>LR: renderLevel
    LR->>W: HEAD: Projection captures matrices, camera, partial tick
    LR->>LR: frame graph: sky, terrain, entities, translucent
    LR->>W: TRIPWIRE section group RETURN (last in the main pass)
    W->>R: begin(camera)
    W->>W: post Render3DEvent (modules add lines and boxes)
    W->>R: end(): upload + one RenderPass per non-empty batch
    MC->>H: GUI pass
    H->>H: vanilla misc overlays (vignette, pumpkin)
    H->>W: wrock:world_overlay → WorldOverlay2DEvent (nametags, health bars, labels)
    H->>H: vanilla HUD (crosshair, hotbar, chat...)
    H->>W: wrock:hud → Render2DEvent (Wrock HUD drawn last, on top)
```

Overlays draw at the end of the `TRIPWIRE` group because Fabric's `BEFORE_DEBUG_RENDER` runs
before the frame graph's clear pass (anything drawn there is wiped). If that hook doesn't fire
for two frames (Sodium replaces chunk rendering), `BEFORE_TRANSLUCENT` takes over. With Iris
shaders on, `IrisCompat` maps Wrock's custom pipelines to shader-pack programs.

## Chunk scanning

```mermaid
flowchart LR
    Load["Chunk loaded<br/>or block changed"] --> Snap["Snapshot on the client thread:<br/>copy only sections whose palette<br/>might contain a wanted state"]
    Snap --> Q["Bounded queue (512)"]
    Q --> Worker["Wrock-ChunkScanner thread:<br/>LightScan, BlockMatchScan, BaseScan"]
    Worker --> Results["Immutable results in a<br/>ConcurrentHashMap per channel"]
    Results --> View["ScanView: nearest-first order,<br/>refreshed once a second"]
    View --> Draw["Render: early exit by distance,<br/>Y-range skip, frustum cull, cap"]
    WC["World change"] -->|"new generation:<br/>stale jobs dropped"| Q
    Full["Queue full"] -->|"chunk kept pending,<br/>resubmitted later"| Q
```

Each scanning module (LightESP, BlockESP, Search, BaseFinder) registers a *channel* with an
interest predicate. One snapshot of a chunk feeds every active channel, and sections whose
palette can't contain anything of interest are never copied or iterated.

## Threads

| Thread | What runs there |
|---|---|
| Render (main) thread | Ticks, modules, events, rendering, UI. Everything not listed below. |
| `Wrock-ChunkScanner` | Scan jobs on chunk snapshots. Reads only immutable data; publishes immutable results. |
| `Wrock-Config-IO` | Profile and store writes (write to a temp file, then atomic rename). |
| Netty | `PacketEvent.Receive` listeners. The profiler ignores this thread. |

## Performance

- `EventBus.post` iterates a cached listener array (rebuilt only on (un)subscribe) and doesn't
  allocate. Events are reused singletons where possible.
- Every module tick and every module event handler is a profiler section; `.profiler` shows them
  and Wrock's total per frame (see `TESTING.md`).
- 3D overlays: callers frustum- and distance-cull, then add to one of four batches (lines and
  quads, depth-tested or not). That's at most four draw calls a frame for all modules together.
- The Performance module trades quality for frame rate in vanilla's options and Wrock's own caps.
