Wrock Client **1.2** for **Minecraft 1.21.11** fills the Movement panel and adds speed-ups for building and mining, an FPS fix for crowded spots, and an Inventory HUD.

## Download

- **`wrock-client-1.2.jar`**: put it in your `mods` folder with [Fabric API](https://modrinth.com/mod/fabric-api). Needs Fabric Loader 0.20.1+ and Java 21.
- **`wrock-pack.mrpack`**: the full companion modpack (Wrock plus Sodium, Lithium, Iris and more). Import it into the Modrinth App, Prism Launcher or ATLauncher.

Press **Right Shift** in game to open the ClickGUI, or type `.help` in chat.

## New in 1.2

**Movement**
- **Flight**: fly in survival; WASD, jump to rise, sneak to sink, hover when idle
- **Speed**: walk and run faster
- **NoFall**: no fall damage
- **Step**: walk up full blocks
- **Jesus**: walk on water (lava optional)
- **Spider**: climb walls
- **SafeWalk**: never walk off edges
- **Parkour**: jumps at the very edge of a block
- **NoJumpDelay**: no wait between jumps
- **AutoWalk**: keeps walking forward

**Player**
- **FastUse**: shorter wait between right-clicks
- **FastBreak**: no pause between blocks

**Performance**
- **EntityCap**: draws at most N entities of one type per chunk section, so mob farms, item piles and XP fountains stop eating your FPS

**HUD**
- **Inventory**: your main inventory with stack counts (enable it in the HUD editor)

As before, modules that give an advantage only run in singleplayer, your LAN world, or servers you whitelist.

## Known limitations

- No anticheat bypasses: movement modules are for your own worlds.
- NoFall can chip a little health on extremely long drops at terminal speed.
- Xray doesn't work with Sodium (it refuses to enable and says why).
- No combat modules.

MIT licensed.
