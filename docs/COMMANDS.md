# Commands

Type in chat with the `.` prefix. Commands run client-side and are never sent to the server.
Tab completes command names, modules, settings, values, profiles, friends, keys and waypoints.
A message counts as a command only if `.` is followed by a letter, so `...` is still sent as chat.

| Command | What it does |
|---|---|
| `.toggle <module>` (`.t`) | Turns a module on/off. Cheat modules only work where the safety gate allows. |
| `.bind <module> <key>` / `.unbind <module>` | Keybinds (`.bind Sprint g`, `.bind ESP none`). |
| `.set <module> <setting> <value>` | Changes a setting. Spaces in setting names: `Through_walls` or `"Through walls"`. Lists: `.set ESP Targets players,mobs` / `all` / `none`. |
| `.get <module> [setting]` | Shows settings. |
| `.modules [category]` (`.list`) | Lists modules (`+` = on). |
| `.config save [name]` / `load <name>` / `list` / `delete <name>` | Profiles in `config/wrock/profiles/`. Changes autosave to the active profile 1 s after you stop editing. |
| `.config export <name>` / `import <file> [name]` | Share profiles through `config/wrock/exports/`. Imports are validated and migrated. |
| `.friend add/remove <name>`, `list`, `clear` (`.f`) | Friends get their own color in ESP, Nametags and Tracers, and are excluded by "Ignore friends" target filters. |
| `.macro add <key> <line>`, `remove <key>`, `list`, `clear` | Lines run in order on key press: `.command`, `/server command`, or chat. Max 10 lines. |
| `.waypoint add <name> [x y z]`, `remove <name>`, `list` (`.wp`) | Per world and dimension. |
| `.whitelist add/remove <address>`, `list` | Servers **you own** where cheat modules may run (`safety.json`). |
| `.bases` | Opens BaseFinder's ranked chunk list (coordinates, score, "Waypoint" button). |
| `.profiler` | Opens the profiler: time per module hook, Wrock's total per frame, anything over 1 ms flagged. |
| `.panic` | Disables every module, forgets which were on, closes screens. |
| `.help [command]` (`.?`) | Help. |

## How module state is remembered

The profile records which modules you **want** on. UI modules (HUD, Notifications) come back
immediately. Cheat modules come back one second into a world the safety gate allows: never
in menus, and never on a server that isn't whitelisted. Being switched off by the gate or by
leaving a world doesn't change what you want. Toggling it yourself does.
