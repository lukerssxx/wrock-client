# Testing

## Automated

```
./gradlew build      # compiles and runs the unit tests (JUnit 5)
./gradlew test       # tests only
```

252 tests. Only the module-construction test
boots the game registries; the rest need no Minecraft runtime. They cover the logic behind the
client:

| Area | What's tested |
|---|---|
| Event bus | priority order, cancellation, unsubscribe, no-listener fast path, per-listener profiling |
| Settings / config | ranges, parsing, suggestions, profile save and load, v1 to v2 migration, atomic writes |
| SafetyGate | singleplayer / LAN host / whitelist decisions, lock on leave, "wanted" modules |
| Modules / commands | every registered module constructs with unique setting and module names; toggles, binds, `.` command parsing and suggestions |
| Rotation, targeting, inventory | angle math, GCD snapping, client-mode rotation following the mouse, frame smoothing, aim convergence with no overshoot below 1 degree per tick, sorting and filtering, click planning |
| Profiler | windows, nesting, top-level totals, ignoring other threads |
| Performance | preset ordering and vanilla value ranges |
| Render math | projection, frustum, animation springs, GUI shapes |
| HUD layout | anchors, snapping, clamping, flowing around other elements |
| ChunkScanner | off-thread scans, stale-job discard on world change, back-pressure and resubmission |
| Scans | LightESP buckets, block matching (Y-ordered results, out-of-range skipping), BaseFinder scoring and base height |
| Trajectories / HoleESP | projectile physics against vanilla's order of operations, hole rules |
| Classification | BaseFinder and LightESP block categories, ChunkTrail packing, Breadcrumbs break distance |

## Manual test script

### Setup

1. `./gradlew runClient`.
2. On Wrock's main menu, **Singleplayer → Create New World**: Creative, **World Type: Superflat**,
   **Allow Commands: On**. The HUD shows **Unlocked · Singleplayer**.
3. Freeze time and weather so lighting stays comparable:
   `/gamerule advance_time false` (1.21.11 name; older versions use `doDaylightCycle`), `/weather clear`.
4. Spawn targets that stay put: `/summon husk ~5 ~ ~5 {NoAI:1b}`, `/summon cow ~-5 ~ ~5 {NoAI:1b}`
   (husks don't burn in daylight).

### Safety gate

| Step | Expect |
|---|---|
| In the singleplayer world, `.t esp` | ESP turns on. |
| Open to LAN (Esc → Open to LAN) | Still unlocked (you host it). |
| Leave the world | Cheat modules switch off silently; UI modules stay on. |
| Join a server that isn't on the whitelist | Warning screen once; every cheat module stays off; `.t esp` says "is locked here". |
| `.whitelist add <your server>` and rejoin | Unlocked; modules you had on come back after a second. |

### Client and interface

| Step | Expect |
|---|---|
| Main menu | Wrock logo, buttons, changelog panel (scrollable), Mods screen with Modrinth links; "Vanilla menu" opens the normal title screen once. |
| Right Shift | ClickGUI: drag and collapse panels, scroll, toggle rows (animated), expand settings, sliders, color picker, dropdowns, key capture. Search field matches fuzzily ("le" finds LightESP). |
| ClickGUI theme (ClickGUI module settings) | Accent color, rounding, blur and font apply immediately. |
| `.t hudeditor` | Drag elements (snap lines show), scroll to scale, right-click to hide, click for settings, R resets, Esc saves. |
| Enable many modules plus the Minimap | The module list continues below the minimap (and the potion list) instead of overlapping it. |
| Notifications | Toggling a module shows a toast that slides in; stacked toasts glide. |
| `.config save test`, change something, `.config load test` | The saved state comes back. |
| `.panic` | Everything off, screens closed. |

### Render

| Module | Setup | Expect |
|---|---|---|
| ESP / Tracers / Nametags / HealthBars | `/summon` a few mobs with `{NoAI:1b}` | Box, Filled, 2D and Glow modes align with the mobs; nametags show health, gear and distance. HealthBars only shows mobs in sight unless "Through walls" is on |
| Chams | stand behind a wall from the mobs | Models are visible through the wall |
| Xray / Fullbright | go underground | Only ores and valuables render; caves are fully lit |
| StorageESP / Search / BlockESP | place chests, barrels, shulkers; `.set Search Query chest` | Colored boxes through walls; Search shows a count and nearest-distance readout |
| LightESP | place torches, lanterns, glowstone | Boxes by light type; "Density" mode marks clusters |
| BaseFinder | place storage, workstations and lights in one chunk; `.bases` | That chunk ranks first; its marker sits at the build's height; "Waypoint" adds a waypoint there |
| HoleESP | 1x1 obsidian or bedrock hole (floor plus four sides) | Green (bedrock) or yellow (obsidian) column, visible from any angle |
| WaypointESP | `.wp add Base` and walk away | Beam, box and a distance label |
| Trajectories | hold a bow or snowballs | An arc from your hand to a landing marker, plus an entity highlight when it would hit one |
| Breadcrumbs / ChunkTrail | walk, then `/tp` somewhere | A trail with no line across the teleport; chunk squares on the ground you walked |
| Freecam | toggle, fly with WASD, Space, Shift | Your body stays put and is visible; no first-person hand |
| Zoom | hold or toggle; scroll | FOV narrows smoothly; sensitivity scales |
| NoRender | `/bossbar`, a sidebar scoreboard, fire, water | Each enabled overlay disappears |
| TimeChanger / WeatherChanger | toggle | Sky, light and rain change on your screen only (the hook skips the server's level) |
| DamageNumbers | hit a mob | Floating damage numbers and a combo counter |

Previews of each are in `docs/previews/s4-*.png`.

### Movement

| Module | Setup | Expect |
|---|---|---|
| Sprint | Hold W | Sprints without the sprint key; no FOV pulsing against a wall; works with vanilla Toggle Sprint on. |

### Movement, player and performance (1.2)

Survival mode. Build a stone runway in the air (`/fill 38 100 -182 42 100 -122 stone`) for the
movement checks; read positions off the Coordinates HUD.

| Module | Setup | Expect |
|---|---|---|
| Flight | `/tp @s ~ 150 ~`, enable | Hovers with no keys; jump rises, sneak sinks, W flies forward; no kick |
| NoFall | Enable, `/tp @s ~ ~40 ~` over land | Full health after landing (control: a 20-block drop without it hurts) |
| Speed | Walk 3 s on the runway, off then on | About 1.6x the distance, no rubberbanding |
| Step | A 1-block rise across the runway | Walks up without jumping (blocked without it) |
| Spider | A 20-block wall across the runway | Walking into it climbs it |
| SafeWalk | Walk off the runway's end | Stops at the edge without sneaking |
| Parkour | A 3-block gap in the runway, sprint at it | Jumps at the edge and lands on the far side |
| Jesus | `/tp` into deep water | Rises to the surface and walks across it; sneak dives |
| AutoWalk | Enable on the runway | Walks forward with no keys; stops when disabled |
| FastBreak / FastUse / NoJumpDelay | Mine, place, hold jump | No pause between blocks or jumps; no errors |
| EntityCap | 26 chickens in one spot | Module list shows "N hidden"; only 16 per section drawn |
| Inventory HUD | HUD editor, right-click Inventory | Main inventory with counts at the top center |

Results in the build environment: all of the above worked. FastBreak, FastUse and NoJumpDelay
were smoke-tested only (no timing measurement).

### Player, world and misc (1.1)

Switch to survival (`/gamemode survival`) for these.

| Module | Setup | Expect |
|---|---|---|
| AutoTool | shovel, pickaxe and axe in the hotbar; mine stone | Switches to the pickaxe before the first hit; back to your slot when you let go |
| BlockSelection / BreakIndicators | look at stairs; mine obsidian | Outline follows the stair shape; a green-to-red fill rises up the block as it breaks |
| AutoEat | `/effect give @s hunger 30 255`, food in the hotbar | Eats when hunger drops to the threshold; skips rotten flesh |
| AutoReplenish | 3 torches in the hotbar, 64 in the inventory | The hotbar stack is topped up to 64 |
| DeathWaypoint + AutoRespawn | `/kill @s` | Chat shows the death coordinates, `.wp list` has "Death", you respawn without clicking |
| AntiAFK | `.set AntiAFK Interval 5`, stand still | Every 5 s you jump, turn or swing |
| AutoFish | stand by water with a rod, cast once | Reels in on each bite and recasts |
| BetterChat | say the same line three times | One line with a timestamp and "(x3)" |
| AutoReconnect | join a server, then get disconnected (stop the server or `/kick` yourself) | The disconnect screen counts down and reconnects |

Results in the build environment: all of the above worked except AutoReconnect, which needs a
real server and wasn't tested there.

### Performance

| Step | Expect |
|---|---|
| Note `options.txt` (render/simulation distance, particles, clouds, shadows, menu blur), then `.t performance` | Values switch to Balanced (10 / 8 / 0.75 / decreased / fast / on / 3). |
| `.set Performance Preset max_fps` | 6 / 5 / 0.5 / minimal / off / off / 0; LightESP's "Max rendered" drops to 250. FPS rises. |
| `.t performance` | Every value is back to what you noted (anything you changed yourself meanwhile is kept). |
| Enable about 20 modules, `.set LightESP Radius 128`, `.profiler` | All rows within budget on a real GPU; "Wrock total" is a small share of frame time. Red rows show what to tune. |

## Compatibility matrix (render mixins)

Tested in a singleplayer world with the exact jars the modpack resolves (hashes checked against
`build/modpack/modrinth.index.json`). Previews: `docs/previews/s7-*.png`.

| Setup | Result |
|---|---|
| Vanilla 1.21.11 + Fabric API 0.141.6 | Works: the checklist above, except NoRender's fire and water overlays and Zoom's scroll adjust (not exercised yet) |
| + Sodium 0.8.14 | Works: no mixin conflicts at startup. ESP, Tracers, Nametags, HealthBars, StorageESP and depth-tested HoleESP all render correctly. **Xray** can't work (Sodium replaces the chunk builder it hooks), so it refuses to turn on and says why. |
| + Sodium + Iris 1.10.8, shaders off | Works, same as Sodium alone |
| + Sodium + Iris, shaders on (Complementary Reimagined r5.10) | Works: ESP boxes, Tracers, Nametags and HealthBars render with the pack. This needed a fix: Wrock now registers its custom pipelines with Iris (`IrisCompat`, Iris API v0 `assignPipeline`); before that, Iris logged "Missing program wrock:pipeline/... in override list" and dropped the 3D overlays. |

To repeat the shader test: put the Sodium and Iris jars in `run/mods`, a pack in
`run/shaderpacks`, and press K in game to toggle shaders.

## Performance

`.profiler` opens the profiler: every module tick and every module event handler is timed
separately (avg and max ms per call, calls per second, cost per frame), plus "Wrock total", the
time all of Wrock took per frame. Sections over 1.0 ms per call or per frame are flagged in red.

The spec's FPS target (within 10% of baseline with 20 modules on and LightESP at radius 128)
can't be measured meaningfully in the build environment: it renders on a CPU (Mesa llvmpipe,
4-8 FPS), where frame time is dominated by software rasterization. "Wrock total" is the honest
number from that setup; measure FPS on a real GPU before a recording.
