package wrock.ui.menu;

import java.util.List;

/**
 * Recommended companion mods. Mod ids were read from each mod's real {@code fabric.mod.json} in
 * its 1.21.11 Fabric build on Modrinth (2026-11-29). Wrock never bundles them; it only checks
 * whether they're installed and links to Modrinth.
 */
public final class CompanionMods {
    /** @param available whether a Fabric build exists for 1.21.11 */
    public record Mod(String name, String modId, String slug, String purpose, String license, boolean available) {
        public String url() {
            return "https://modrinth.com/mod/" + slug;
        }
    }

    public static final List<Mod> ALL = List.of(
            new Mod("Sodium", "sodium", "sodium", "Rendering engine, big FPS gains", "Polyform Shield 1.0.0", true),
            new Mod("Lithium", "lithium", "lithium", "Game logic / tick optimizations", "LGPL-3.0", true),
            new Mod("Iris Shaders", "iris", "iris", "Shader packs (works with Sodium)", "LGPL-3.0", true),
            new Mod("FerriteCore", "ferritecore", "ferrite-core", "Lower memory use", "MIT", true),
            new Mod("Entity Culling", "entityculling", "entityculling", "Skips hidden entities", "tr7zw Protective License", true),
            new Mod("ImmediatelyFast", "immediatelyfast", "immediatelyfast", "Faster immediate-mode rendering (HUD, text)", "LGPL-3.0", true),
            new Mod("Dynamic FPS", "dynamic_fps", "dynamic-fps", "Lowers FPS when unfocused", "MIT", true),
            new Mod("Krypton", "krypton", "krypton", "Network stack optimizations", "LGPL-3.0", true),
            new Mod("More Culling", "moreculling", "moreculling", "Extra block culling", "GPL-3.0", true),
            new Mod("Sodium Extra", "sodium-extra", "sodium-extra", "Extra video options for Sodium", "LGPL-3.0", true),
            new Mod("Reese's Sodium Options", "reeses-sodium-options", "reeses-sodium-options", "Better Sodium options screen", "MIT", true),
            new Mod("Mod Menu", "modmenu", "modmenu", "Mod list and config screens", "MIT", true),
            new Mod("Cloth Config", "cloth-config", "cloth-config", "Config library used by other mods", "LGPL-3.0", true),
            new Mod("Xaero's Minimap (optional)", "xaerominimap", "xaeros-minimap", "Full-featured minimap", "All Rights Reserved", true),
            new Mod("Xaero's World Map (optional)", "xaeroworldmap", "xaeros-world-map", "Full-screen world map", "All Rights Reserved", true),
            new Mod("ModernFix", "modernfix", "modernfix", "Startup/memory fixes (no 1.21.11 build yet)", "LGPL-3.0", false),
            new Mod("Indium", "indium", "indium", "Not needed: Sodium 0.6+ implements the Fabric Rendering API", "Apache-2.0", false)
    );

    private CompanionMods() {
    }
}
