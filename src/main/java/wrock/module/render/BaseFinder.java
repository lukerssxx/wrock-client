package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import wrock.core.WrockClient;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Projection;
import wrock.render.Renderer2D;
import wrock.scan.BaseScan;
import wrock.scan.ChunkScanner;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.NumberSetting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ranks loaded chunks by how likely they are to contain a player base ({@link BaseScan}: chests,
 * barrels, beds, shulkers, furnaces, crafting tables, concrete, glass, doors, planks/bricks, with
 * a penalty for natural-structure markers). Scanned off-thread with the shared ChunkScanner.
 * Chunks above "Min score" get a floor highlight. {@code .bases} opens the ranked list with
 * coordinates and a button to save a waypoint.
 */
@Module.Info(name = "BaseFinder", description = "Scores chunks for player bases; .bases opens the ranked list.", category = Category.RENDER)
public final class BaseFinder extends Module {
    private final NumberSetting minScore = add(new NumberSetting("Min score", "Highlight chunks scoring at least this", 40, 5, 500, 5));
    private final BoolSetting highlight = add(new BoolSetting("Highlight", "Tint suspicious chunks", true));
    private final ColorSetting color = add(new ColorSetting("Color", "", 0xFFF472B6, true));

    private volatile Map<Block, BaseScan.Indicator> indicators = Map.of();
    private ChunkScanner<BlockState>.Channel<BaseScan.Result> channel;

    /** One ranked chunk. */
    public record Entry(int chunkX, int chunkZ, BaseScan.Result result, double distance) {
        public int blockX() { return chunkX * 16 + 8; }
        public int blockZ() { return chunkZ * 16 + 8; }
    }

    private ChunkScanner<BlockState>.Channel<BaseScan.Result> channel() {
        if (channel == null) {
            channel = WrockClient.get().scans().scanner().register("BaseFinder", s -> indicators.containsKey(s.getBlock()),
                    src -> BaseScan.scan(src, s -> indicators.get(s.getBlock())));
        }
        return channel;
    }

    /** Classifies every registered block once (client thread). */
    static Map<Block, BaseScan.Indicator> classifyAll() {
        Map<Block, BaseScan.Indicator> map = new IdentityHashMap<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            BaseScan.Indicator i = classify(BuiltInRegistries.BLOCK.getKey(b).getPath());
            if (i != null) {
                map.put(b, i);
            }
        }
        return Collections.unmodifiableMap(map);
    }

    /** Block id path to indicator (package-visible for tests). */
    static BaseScan.Indicator classify(String path) {
        if (path.equals("chest") || path.equals("trapped_chest") || path.equals("barrel") || path.equals("ender_chest")
                || path.endsWith("shulker_box")) {
            return BaseScan.Indicator.STORAGE;
        }
        if (path.endsWith("_bed")) {
            return BaseScan.Indicator.BED;
        }
        switch (path) {
            case "furnace", "blast_furnace", "smoker", "crafting_table", "anvil", "chipped_anvil", "damaged_anvil",
                 "enchanting_table", "brewing_stand", "smithing_table", "loom", "cartography_table", "grindstone",
                 "stonecutter", "fletching_table" -> {
                return BaseScan.Indicator.WORKSTATION;
            }
            case "rail" -> {
                return BaseScan.Indicator.MARKER_RAIL;
            }
            case "cobweb" -> {
                return BaseScan.Indicator.MARKER_COBWEB;
            }
            case "bell" -> {
                return BaseScan.Indicator.MARKER_BELL;
            }
            case "spawner" -> {
                return BaseScan.Indicator.MARKER_SPAWNER;
            }
            case "torch", "wall_torch", "soul_torch", "soul_wall_torch", "lantern", "soul_lantern" -> {
                return BaseScan.Indicator.LIGHT;
            }
            default -> { }
        }
        if (path.endsWith("_concrete")) {
            return BaseScan.Indicator.CONCRETE;
        }
        if (path.endsWith("glass") || path.endsWith("glass_pane")) {
            return BaseScan.Indicator.GLASS;
        }
        if (path.endsWith("_door") || path.endsWith("_trapdoor")) {
            return BaseScan.Indicator.DOOR;
        }
        if (path.endsWith("_planks") || path.equals("bricks") || path.equals("stone_bricks") || path.equals("polished_andesite")
                || path.equals("polished_diorite") || path.equals("polished_granite") || path.equals("smooth_stone")) {
            return BaseScan.Indicator.BUILDING;
        }
        return null;
    }

    @Override
    protected void onEnable() {
        indicators = classifyAll();
        channel().activate();
    }

    @Override
    protected void onDisable() {
        channel().deactivate();
    }

    /** @return scored chunks, best first (allocates; for the list screen) */
    public List<Entry> ranked() {
        List<Entry> out = new ArrayList<>();
        LocalPlayer p = Minecraft.getInstance().player;
        if (channel == null || p == null) {
            return out;
        }
        for (Map.Entry<Long, BaseScan.Result> e : channel.results().entrySet()) {
            int cx = ChunkScanner.keyX(e.getKey()), cz = ChunkScanner.keyZ(e.getKey());
            double dx = cx * 16 + 8 - p.getX(), dz = cz * 16 + 8 - p.getZ();
            if (e.getValue().score() > 0) {
                out.add(new Entry(cx, cz, e.getValue(), Math.sqrt(dx * dx + dz * dz)));
            }
        }
        out.sort((a, b) -> Double.compare(b.result().score(), a.result().score()));
        return out;
    }

    @Override
    public String suffix() {
        return channel == null ? null : Integer.toString(channel.results().size());
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!highlight.isOn() || p == null || channel == null) {
            return;
        }
        double min = minScore.value();
        for (Map.Entry<Long, BaseScan.Result> en : channel.results().entrySet()) {
            double s = en.getValue().score();
            if (s < min) {
                continue;
            }
            int x = ChunkScanner.keyX(en.getKey()) * 16, z = ChunkScanner.keyZ(en.getKey()) * 16;
            // At the base's own height (score-weighted mean Y), not the player's.
            double floor = en.getValue().centerY() + 0.02;
            if (!Projection.visible(x, floor - 1, z, x + 16, floor + 1, z + 16)) {
                continue;
            }
            float strength = (float) Math.min(1, s / (min * 4));
            e.renderer().flatSquare(x, floor, z, x + 16, z + 16, Renderer2D.alpha(color.argb(), (int) (40 + 80 * strength)), true);
            e.renderer().box(x, floor, z, x + 16, floor + 0.01, z + 16, color.argb(), true);
        }
    }
}
