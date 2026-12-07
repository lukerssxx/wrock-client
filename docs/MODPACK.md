# Companion modpack

Wrock never bundles other mods inside its jar. The pack only references each mod's official
Modrinth download, pinned by hash.

## Build the pack

```
./gradlew build                      # builds build/libs/wrock-client-<version>.jar
python3 tools/resolve_mods.py        # resolves mods, writes build/modpack/
python3 tools/resolve_mods.py --verify   # also downloads every file and checks its sha512
```

The mod list is `tools/modpack.json`: Minecraft version, loader, and per mod its Modrinth slug,
whether it's required, and why it's there. The script, for each mod:

1. picks the newest **release** for Minecraft 1.21.11 + Fabric (or the newest beta, flagged in
   the output, if there's no release);
2. adds missing **required dependencies** automatically (e.g. Mod Menu pulls in Text Placeholder API);
3. reports **incompatibilities**: mods with no build for the target version (skipped, or an
   error if required) and declared incompatibilities between mods in the pack.

Exit status is 0 only if every required mod resolved with no incompatibility.

## Outputs (`build/modpack/`)

| File | What |
|---|---|
| `modrinth.index.json` | Modrinth pack index (format 1): path, sha1, sha512, size and download URL per mod. Optional mods are marked `optional`, so launchers let you untick them. |
| `wrock-pack.mrpack` | Importable pack (Modrinth App, Prism Launcher, ATLauncher...). Includes Wrock's jar under `overrides/mods/` unless `--no-wrock`. |
| `launcher_profile.json` | A profile entry for the official Minecraft Launcher (`lastVersionId` = `fabric-loader-0.20.1-1.21.11`, own game directory, 4 GB). Install Fabric Loader 0.20.1 for 1.21.11 with the Fabric installer first. |
| `CREDITS.md` | Every mod in the pack with its license and Modrinth link. |

## Last resolution (November 2026)

17 mods resolved, all downloads verified. Skipped because they have no 1.21.11 build: **Indium**
(not needed; Sodium 0.6+ implements the Fabric Rendering API itself) and **ModernFix**.

Compatibility with Wrock was tested in game for Sodium and Iris (shaders on and off); see
`docs/TESTING.md`.
