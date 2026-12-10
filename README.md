# Wrock Client

A Fabric utility client for **Minecraft 1.21.11**, made for showcasing on **private worlds and
servers you own**. It has a modern ClickGUI and HUD, ESP-style render modules, an off-thread chunk
scanner (LightESP, BaseFinder, Search) and a performance toolkit, plus a companion modpack.

**Website: https://wrock-client.pages.dev** · **Download: [Releases](https://github.com/lukerssxx/wrock-client/releases)**

![Main menu](docs/previews/v12-main-menu.png)

| | |
|---|---|
| ![ClickGUI](docs/previews/s3-clickgui.png) | ![ESP, nametags, health bars](docs/previews/s4-entities.png) |
| ![BaseFinder](docs/previews/s4-bases-screen.png) | ![Profiler](docs/previews/s7-profiler.png) |

## Safety gate

Cheat modules work **only** in singleplayer, in a LAN world you host, or on servers whose address
you've added to the whitelist (`.whitelist add <address>`, stored in `config/wrock/safety.json`).
Anywhere else, Wrock shows a warning once and keeps every cheat module switched off. Interface and
visual-only modules (HUD, ClickGUI, Zoom, NoRender, Performance...) work everywhere. Use it on
worlds and servers you own.

## Install

**Requirements:** Minecraft 1.21.11, Fabric Loader 0.20.1+, Fabric API, Java 21.

- **Jar only:** download `wrock-client-1.2.jar` from [Releases](https://github.com/lukerssxx/wrock-client/releases) and put it with Fabric API in your `mods` folder.
- **Full pack:** import `wrock-pack.mrpack` into the Modrinth App, Prism Launcher or ATLauncher.
  It adds Wrock plus Sodium, Lithium, Iris, FerriteCore, Entity Culling, ImmediatelyFast, Dynamic
  FPS, Mod Menu and more (optional mods can be unticked). See [docs/MODPACK.md](docs/MODPACK.md).

## Build from source

```
./gradlew build          # jar in build/libs/, runs the unit tests
./gradlew runClient      # starts a development client
python3 tools/resolve_mods.py [--verify]   # builds the modpack into build/modpack/
```

## Using it

| | |
|---|---|
| **Right Shift** | ClickGUI: drag panels, search modules, expand a row for its settings. The ClickGUI module's own settings are the theme (accent, rounding, blur, font). |
| **`.` commands** | Type in chat, with tab completion: `.t esp`, `.set LightESP Radius 96`, `.bind Zoom c`, `.bases`, `.profiler`, `.panic`. Full list: [docs/COMMANDS.md](docs/COMMANDS.md). |
| **HUD editor** | `.t hudeditor`: drag elements (with snapping), scroll to scale, right-click to hide, click for settings. |
| **Keybinds** | Every module except ClickGUI starts unbound: `.bind <module> <key>` or the Keybind row in the ClickGUI. |
| **Profiles** | Settings autosave to the active profile; `.config save/load/list/export/import`. Files live in `config/wrock/`. |

## Modules

"Cheat" modules are gated as described above.

### Render

| Module | Cheat | What it does |
|---|---|---|
| ESP | yes | Highlights entities through walls: box, filled, 2D or glow outline. |
| Tracers | yes | Lines from your crosshair to entities. |
| Nametags | yes | Readable nametags with health, distance and gear. |
| Chams | yes | Entity models visible through walls. |
| Skeleton | yes | Player skeletons through walls. |
| HealthBars | yes | Health bars beside entities in sight (optionally through walls). |
| StorageESP | yes | Chests, barrels, shulkers, furnaces and more. |
| BlockESP | yes | Chosen blocks through walls. |
| Search | yes | Find blocks by name, with tracers and a live count. |
| LightESP | yes | Light sources through walls; density mode finds lit-up areas. |
| BaseFinder | yes | Scores chunks for signs of player bases; `.bases` lists them, ranked, with waypoint buttons. |
| HoleESP | yes | Safe (blast-proof) 1x1 holes nearby. |
| Xray | yes | Only ores and valuables render. Needs vanilla chunk rendering, so it's unavailable with Sodium. |
| Fullbright | yes | See in the dark (night-vision lightmap, no gamma hacks). |
| Freecam | yes | Fly the camera while your player stays put. |
| WaypointESP | no | Your waypoints with beams and labels. |
| Trajectories | no | Where arrows, crossbow bolts, tridents, throwables and potions will land, from your hand. |
| Breadcrumbs | no | A fading trail of your path. |
| ChunkTrail | no | The chunks you've already visited. |
| Zoom | no | Smooth zoom; scroll to adjust. |
| NoRender | no | Hides hurt cam, fire and water overlays, pumpkin, boss bar, scoreboard and more. |
| TimeChanger | no | Client-side time of day. |
| WeatherChanger | no | Client-side clear, rain or thunder. |
| BlockSelection | no | Colored outline and fill for the block you're looking at, following its real shape. |
| BreakIndicators | no | Break progress on blocks being mined (yours and other players'), green to red. |

### Movement

| Module | Cheat | What it does |
|---|---|---|
| Sprint | yes | Sprints whenever vanilla allows it. |
| AutoWalk | no | Keeps walking forward until you turn it off. |
| Flight | yes | Fly in survival: WASD to move, jump to rise, sneak to sink, hover when nothing is pressed. |
| Speed | yes | Walk and run faster (multiplier, optionally in the air too). |
| NoFall | yes | No fall damage. |
| Step | yes | Walk up full blocks (or higher) without jumping. |
| Jesus | yes | Walk on water (and lava, optionally); sneak to dive. |
| Spider | yes | Climb walls by walking into them. |
| SafeWalk | yes | Never walk off block edges, without sneaking. |
| Parkour | yes | Jumps for you at the very edge of a block. |
| NoJumpDelay | yes | No wait between jumps while holding jump. |

### Player

| Module | Cheat | What it does |
|---|---|---|
| AutoEat | yes | Eats from your hotbar when you get hungry; skips harmful food. |
| AutoTool | yes | Switches to the best hotbar tool for the block you mine, then back. |
| AutoReplenish | yes | Refills hotbar stacks from your inventory as you use them. |
| AntiAFK | yes | Jumps, turns or swings now and then so you aren't marked idle. |
| AutoRespawn | no | Respawns for you when you die (never in hardcore). |
| DeathWaypoint | no | Saves a "Death" waypoint and posts your coordinates when you die. |
| FastUse | yes | Shorter wait between right-clicks (placing blocks, throwing items). |
| FastBreak | yes | No pause between breaking one block and starting the next. |

### World

| Module | Cheat | What it does |
|---|---|---|
| AutoFish | yes | Reels in when a fish bites and casts again. |

### Misc

| Module | Cheat | What it does |
|---|---|---|
| AutoReconnect | no | Reconnects to the server after a disconnect, with a countdown button. |
| BetterChat | no | Timestamps, and anti-spam that folds repeated lines into one ("(x3)"). |

### Performance

| Module | Cheat | What it does |
|---|---|---|
| Performance | no | Quality, Balanced and Max FPS presets for view distances, particles, clouds, shadows, blur and Wrock's ESP caps. Everything is restored when you turn it off. |
| EntityCap | no | Draws at most N entities of one type per chunk section (mob farms, item piles, XP), skipping the rest. Players and named mobs are never hidden. |

### Client

| Module | What it does |
|---|---|
| ClickGUI | The module GUI (Right Shift). |
| HUD | Watermark, FPS/ping/TPS, coordinates, module list, armor, inventory, potions, keybinds, notifications, minimap, radar, target info, combo counter, damage numbers. |
| HUDEditor | Layout editor for the HUD. |
| MainMenu | Wrock's title screen with a changelog and a companion-mods screen. |
| Notifications | Animated toasts for toggles and warnings. |

## Compatibility

Tested with **Sodium 0.8.14** and **Iris 1.10.8** (shaders on and off, with Complementary
Reimagined). Overlays render in every combination; Xray is unavailable under Sodium. Details and
the test procedure: [docs/TESTING.md](docs/TESTING.md).

## Known issues and not implemented

- **Combat modules** (spec Stage 5: KillAura, AimAssist, AutoCrystal and the rest, plus practice
  mode) are **not implemented**. Their groundwork (aim math, camera smoothing, explosion-damage
  math, with unit tests) is in `wrock.core.combat` but no module uses it.
- **No anticheat bypasses.** Movement modules are built for your own worlds (where the safety gate
  lets them run) and make no attempt to hide from server anticheats.
- **NoFall** can still chip a little health on extremely long drops at full terminal speed.
- **Step** was tested at 1 block; higher settings weren't tested in game.
- **AutoReconnect** has unit tests but wasn't tested against a live server.
- **Xray** doesn't work with Sodium (it refuses to enable and says why).
- **Chams** can't give friends a different color; **Skeleton** is an approximation of each pose.
- The spec's two-pass **Kawase blur** isn't implemented; menus use Minecraft's built-in blur.
- The spec's **FPS target** (20 modules within 10% of baseline) wasn't measurable in the build
  environment (software rendering); the profiler measured Wrock at about 4% of frame time there.
  Check it on a real GPU.
- **Indium** and **ModernFix** are left out of the pack: no 1.21.11 builds yet (Indium isn't needed
  with Sodium 0.6+).

## Documentation

| | |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Components, threads, tick and frame flow (Mermaid diagrams). |
| [docs/MIXINS.md](docs/MIXINS.md) | Every mixin: target, injection point, why. |
| [docs/COMMANDS.md](docs/COMMANDS.md) | All `.` commands. |
| [docs/TESTING.md](docs/TESTING.md) | Unit tests, manual test script, compatibility matrix, performance. |
| [docs/MODPACK.md](docs/MODPACK.md) | Building and verifying the companion modpack. |
| [website/README.md](website/README.md) | Editing and deploying the website. |

## Credits

- **Minecraft** by Mojang Studios. Wrock uses Mojang's official mappings.
- **Fabric Loader** and **Fabric API** by the FabricMC team, Apache-2.0; **Fabric Loom** (build tool), MIT.
- **Inter** typeface by Rasmus Andersson, SIL Open Font License 1.1 (bundled; license in
  `licenses/Inter-OFL.txt` inside the jar).
- **MixinExtras** by LlamaLad7, MIT (ships with Fabric Loader).

Companion pack mods are referenced by their official Modrinth downloads and never bundled in
Wrock's jar:

| Mod | License |
|---|---|
| [Fabric API](https://modrinth.com/mod/fabric-api) | Apache-2.0 |
| [Sodium](https://modrinth.com/mod/sodium) | Polyform Shield 1.0.0 |
| [Lithium](https://modrinth.com/mod/lithium) | LGPL-3.0-only |
| [Iris Shaders](https://modrinth.com/mod/iris) | LGPL-3.0-only |
| [FerriteCore](https://modrinth.com/mod/ferrite-core) | MIT |
| [Entity Culling](https://modrinth.com/mod/entityculling) | tr7zw Protective License |
| [ImmediatelyFast](https://modrinth.com/mod/immediatelyfast) | LGPL-3.0-or-later |
| [Dynamic FPS](https://modrinth.com/mod/dynamic-fps) | MIT |
| [Krypton](https://modrinth.com/mod/krypton) | LGPL-3.0-only |
| [More Culling](https://modrinth.com/mod/moreculling) | GPL-3.0-only |
| [Sodium Extra](https://modrinth.com/mod/sodium-extra) | LGPL-3.0-only |
| [Reese's Sodium Options](https://modrinth.com/mod/reeses-sodium-options) | MIT |
| [Mod Menu](https://modrinth.com/mod/modmenu) | MIT |
| [Text Placeholder API](https://modrinth.com/mod/placeholder-api) | LGPL-3.0-only |
| [Cloth Config API](https://modrinth.com/mod/cloth-config) | LGPL-3.0-only |
| [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap) (optional) | All Rights Reserved |
| [Xaero's World Map](https://modrinth.com/mod/xaeros-world-map) (optional) | All Rights Reserved |

## License

Wrock Client is open source under the [MIT License](LICENSE): use it, change it, share it, as long
as the copyright notice stays. The bundled Inter font keeps its own license (SIL OFL 1.1), and the
companion-pack mods keep theirs (see Credits).

Contributions are welcome: open an issue or a pull request at
https://github.com/lukerssxx/wrock-client.
