Wrock Client **1.1** for **Minecraft 1.21.11** adds 11 utility modules and three new ClickGUI panels (Player, World, Misc).

## Download

- **`wrock-client-1.1.jar`**: put it in your `mods` folder with [Fabric API](https://modrinth.com/mod/fabric-api). Needs Fabric Loader 0.20.1+ and Java 21.
- **`wrock-pack.mrpack`**: the full companion modpack (Wrock plus Sodium, Lithium, Iris and more). Import it into the Modrinth App, Prism Launcher or ATLauncher.

Press **Right Shift** in game to open the ClickGUI, or type `.help` in chat.

## New in 1.1

**Player**
- **AutoTool**: switches to the best hotbar tool for the block you mine, then back
- **AutoEat**: eats from your hotbar when you get hungry; skips harmful food
- **AutoReplenish**: refills hotbar stacks from your inventory
- **AntiAFK**: jumps, turns or swings now and then so you aren't marked idle
- **AutoRespawn**: respawns for you (never in hardcore)
- **DeathWaypoint**: saves a "Death" waypoint and posts your coordinates

**World**
- **AutoFish**: reels in on a bite and casts again

**Misc**
- **AutoReconnect**: reconnects after a disconnect, with a countdown button
- **BetterChat**: timestamps, and anti-spam that folds repeats into one line

**Render**
- **BlockSelection**: colored outline and fill that follows the block's real shape
- **BreakIndicators**: break progress on blocks being mined, green to red

As before, modules that give an advantage only run in singleplayer, your LAN world, or servers you whitelist.

## Known limitations

- Xray doesn't work with Sodium (it refuses to enable and says why).
- AutoReconnect wasn't tested against a live server.
- No combat modules.

MIT licensed.
