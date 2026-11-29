package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BlockListSetting;
import wrock.setting.BoolSetting;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Only the listed blocks are meshed. Everything else becomes invisible, and occlusion is
 * disabled so the blocks are visible through the world.
 *
 * <p>Hooks (vanilla renderer): {@code SectionCompilerMixin} makes non-listed blocks
 * {@code INVISIBLE}, skips fluids and stops marking blocks opaque for the visibility graph.
 * {@code ModelBlockRendererMixin} keeps every face of listed blocks. Chunks are rebuilt
 * ({@code LevelRenderer.allChanged}) on toggle and list change. Forces Fullbright while on.</p>
 *
 * <p><b>Sodium:</b> Sodium replaces vanilla's section compiler, so these hooks can't apply. With
 * Sodium installed Xray refuses to turn on and says why, instead of silently doing nothing
 * (tested: see TESTING.md).</p>
 *
 * <p>Thread-safety: chunk meshing runs on worker threads; they read {@link #isShown}, which uses
 * an immutable set published through a volatile field.</p>
 */
@Module.Info(name = "Xray", description = "See ores through the world (vanilla renderer).", category = Category.RENDER)
public final class Xray extends Module {
    private final BlockListSetting blocks = add(new BlockListSetting("Blocks", "Blocks that stay visible", Set.of(
            "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:emerald_ore", "minecraft:deepslate_emerald_ore",
            "minecraft:gold_ore", "minecraft:deepslate_gold_ore", "minecraft:iron_ore", "minecraft:deepslate_iron_ore",
            "minecraft:redstone_ore", "minecraft:deepslate_redstone_ore", "minecraft:lapis_ore", "minecraft:deepslate_lapis_ore",
            "minecraft:coal_ore", "minecraft:deepslate_coal_ore", "minecraft:copper_ore", "minecraft:deepslate_copper_ore",
            "minecraft:nether_gold_ore", "minecraft:nether_quartz_ore", "minecraft:ancient_debris", "minecraft:spawner")));
    private final BoolSetting fluids = add(new BoolSetting("Fluids", "Keep water and lava visible", false));
    private volatile Set<Block> shown = Set.of();
    private volatile boolean active;

    public Xray() {
        blocks.onChange((o, n) -> {
            rebuildSet();
            reload();
        });
        fluids.onChange((o, n) -> reload());
        rebuildSet();
    }

    private void rebuildSet() {
        Set<Block> set = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Block b : BuiltInRegistries.BLOCK) {
            if (blocks.containsId(BuiltInRegistries.BLOCK.getKey(b).toString())) {
                set.add(b);
            }
        }
        shown = Collections.unmodifiableSet(set);
    }

    @Override
    protected String unavailableReason() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium")
                ? "it needs vanilla chunk rendering, which Sodium replaces" : null;
    }

    @Override
    protected void onEnable() {
        active = true;
        reload();
    }

    @Override
    protected void onDisable() {
        active = false;
        reload();
    }

    private void reload() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer != null && mc.level != null) {
            mc.levelRenderer.allChanged();
        }
    }

    /** @return whether meshing is in xray mode (any thread) */
    public boolean active() { return active; }

    /** @return whether {@code state} stays visible (any thread) */
    public boolean isShown(BlockState state) {
        return shown.contains(state.getBlock());
    }

    /** @return whether fluids stay visible */
    public boolean showFluids() { return fluids.isOn(); }

    @Override
    public String suffix() { return Integer.toString(shown.size()); }
}
