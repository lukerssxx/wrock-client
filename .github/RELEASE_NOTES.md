First release of Wrock Client, a Fabric utility client for **Minecraft 1.21.11** made for private worlds and servers you own.

## Download

- **`wrock-client-1.0.jar`**: put it in your `mods` folder with [Fabric API](https://modrinth.com/mod/fabric-api). Needs Fabric Loader 0.20.1+ and Java 21.
- **`wrock-pack.mrpack`**: the full companion modpack (Wrock plus Sodium, Lithium, Iris, FerriteCore, Entity Culling, ImmediatelyFast, Dynamic FPS, Mod Menu and more). Import it into the Modrinth App, Prism Launcher or ATLauncher.

Press **Right Shift** in game to open the ClickGUI, or type `.help` in chat.

## What's in 1.0

- ClickGUI with fuzzy search and a theme editor; HUD with 13 elements and a drag-and-drop editor; custom main menu
- 23 render modules: ESP (box, filled, 2D, glow), Tracers, Nametags, Chams, LightESP, BaseFinder, Search, Xray, Freecam, Trajectories and more
- Performance module (Quality / Balanced / Max FPS) and a per-module profiler (`.profiler`)
- Safety gate: cheat modules only run in singleplayer, your LAN world, or whitelisted servers
- Tested with Sodium 0.8.14 and Iris 1.10.8 (shaders on and off)

## Known limitations

- Xray doesn't work with Sodium (it refuses to enable and says why).
- Combat modules and most movement/world/player modules aren't included.

MIT licensed.
