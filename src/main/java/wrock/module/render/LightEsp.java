package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import wrock.core.WrockClient;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.event.events.TickEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Projection;
import wrock.render.Render3D;
import wrock.render.Renderer2D;
import wrock.scan.ChunkScanner;
import wrock.scan.LightScan;
import wrock.scan.Pos;
import wrock.setting.BlockListSetting;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.EnumSetting;
import wrock.setting.NumberSetting;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Highlights light sources (torches, lanterns, glowstone, lava...).
 *
 * <ul>
 *   <li><b>Scanning</b> is off-thread through {@link ChunkScanner}: on chunk load the chunk is
 *   snapshotted and scanned; sections whose palette has no light source are skipped. The lit set
 *   is every {@code BlockState} with luminance &ge; "Min light", precomputed when that setting
 *   (or the block whitelist) changes, which triggers a rescan.</li>
 *   <li><b>Rendering</b> walks results nearest-first ({@link ScanView}), culls by radius, Y range
 *   and frustum, stops at "Max rendered", and colors by block type.</li>
 *   <li><b>Density mode</b> draws one larger box per 8x8x8 bucket holding at least
 *   "Density threshold" lights. That's where bases and lit-up areas are.</li>
 * </ul>
 * Radius, Y range, colors and the cap are render-time settings (no rescan).
 */
@Module.Info(name = "LightESP", description = "Shows light sources through walls; density mode finds lit-up areas.",
        category = Category.RENDER)
public final class LightEsp extends Module {
    public enum Mode { BLOCKS, DENSITY, BOTH }

    static final int TORCH = 0, LANTERN = 1, GLOW = 2, FIRE = 3, OTHER = 4;

    private final EnumSetting<Mode> mode = add(new EnumSetting<>("Mode", "Individual lights, density buckets, or both", Mode.BLOCKS));
    private final NumberSetting radius = add(new NumberSetting("Radius", "Blocks from you", 64, 16, 256, 8));
    private final NumberSetting minY = add(new NumberSetting("Min Y", "", -64, -64, 320, 1));
    private final NumberSetting maxY = add(new NumberSetting("Max Y", "", 320, -64, 320, 1));
    private final NumberSetting minLight = add(new NumberSetting("Min light", "Minimum luminance (1-15)", 10, 1, 15, 1));
    private final BlockListSetting whitelist = add(new BlockListSetting("Blocks", "Only these blocks (empty = every light source)", Set.of()));
    private final NumberSetting maxRendered = add(new NumberSetting("Max rendered", "Cap on boxes per frame (nearest first)", 800, 50, 5000, 50));
    private final NumberSetting density = add(new NumberSetting("Density threshold", "Lights per 8x8x8 to mark", 6, 2, 64, 1));
    private final BoolSetting throughWalls = add(new BoolSetting("Through walls", "", true));
    private final BoolSetting fill = add(new BoolSetting("Fill", "Translucent box fill", true));
    private final ColorSetting torchColor = add(new ColorSetting("Torch color", "Torches", 0xFFFFB347, true));
    private final ColorSetting lanternColor = add(new ColorSetting("Lantern color", "Lanterns", 0xFFFFD86B, true));
    private final ColorSetting glowColor = add(new ColorSetting("Glow color", "Glowstone, sea lanterns, froglights...", 0xFFFFF4C2, true));
    private final ColorSetting fireColor = add(new ColorSetting("Fire color", "Lava, fire, campfires, magma", 0xFFFF5A36, true));
    private final ColorSetting otherColor = add(new ColorSetting("Other color", "Everything else", 0xFFC4B5FD, true));
    private final ColorSetting densityColor = add(new ColorSetting("Density color", "", 0xFFF472B6, true));

    private volatile Map<BlockState, Byte> lit = Map.of();
    private ChunkScanner<BlockState>.Channel<LightScan.Result> channel;
    private ScanView<LightScan.Result> view;
    private final int[] colors = new int[5];

    public LightEsp() {
        density.visibleWhen(() -> !mode.is(Mode.BLOCKS));
        densityColor.visibleWhen(() -> !mode.is(Mode.BLOCKS));
        minLight.onChange((o, n) -> rebuild());
        whitelist.onChange((o, n) -> rebuild());
    }

    private ChunkScanner<BlockState>.Channel<LightScan.Result> channel() {
        if (channel == null) {
            channel = WrockClient.get().scans().scanner().register("LightESP", s -> lit.containsKey(s),
                    src -> LightScan.scan(src, s -> lit.containsKey(s), s -> lit.get(s)));
            view = new ScanView<>(channel);
        }
        return channel;
    }

    /** Precomputes every block state that counts as a light source (client thread). */
    private void rebuild() {
        int threshold = minLight.intValue();
        Map<BlockState, Byte> map = new IdentityHashMap<>();
        for (BlockState s : Block.BLOCK_STATE_REGISTRY) {
            if (s.getLightEmission() < threshold) {
                continue;
            }
            String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
            if (!whitelist.get().isEmpty() && !whitelist.containsId(id)) {
                continue;
            }
            map.put(s, category(id));
        }
        lit = Collections.unmodifiableMap(map);
        if (channel != null && channel.isActive()) {
            channel.setInterest(s -> lit.containsKey(s));
        }
    }

    static byte category(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        if (path.contains("torch")) {
            return TORCH;
        }
        if (path.contains("lantern") && !path.equals("sea_lantern")) {
            return LANTERN;
        }
        if (path.contains("lava") || path.contains("fire") || path.contains("campfire") || path.contains("magma")) {
            return FIRE;
        }
        if (path.contains("glowstone") || path.equals("sea_lantern") || path.contains("froglight")
                || path.contains("shroomlight") || path.contains("end_rod") || path.contains("beacon") || path.contains("lamp")) {
            return GLOW;
        }
        return OTHER;
    }

    @Override
    protected void onEnable() {
        rebuild();
        channel().activate();
    }

    @Override
    protected void onDisable() {
        channel().deactivate();
    }

    @Override
    public String suffix() {
        return channel == null ? null : Integer.toString(channel.results().size());
    }

    @Subscribe
    private void onTick(TickEvent.Post e) {
        if (view != null) {
            view.maybeSort();
        }
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || view == null) {
            return;
        }
        Render3D r = e.renderer();
        colors[TORCH] = torchColor.argb();
        colors[LANTERN] = lanternColor.argb();
        colors[GLOW] = glowColor.argb();
        colors[FIRE] = fireColor.argb();
        colors[OTHER] = otherColor.argb();
        double px = p.getX(), py = p.getY(), pz = p.getZ();
        double rad = radius.value();
        double rad2 = rad * rad;
        int lowY = minY.intValue(), highY = maxY.intValue();
        int cap = maxRendered.intValue();
        boolean xray = throughWalls.isOn();
        boolean blocks = !mode.is(Mode.DENSITY);
        boolean dens = !mode.is(Mode.BLOCKS);
        int threshold = density.intValue();
        int drawn = 0;
        for (int i = 0; i < view.size() && drawn < cap; i++) {
            LightScan.Result res = view.get(i);
            if (res == null) {
                continue;
            }
            double ccx = res.chunkX() * 16 + 8 - px, ccz = res.chunkZ() * 16 + 8 - pz;
            if (ccx * ccx + ccz * ccz > (rad + 12) * (rad + 12)) {
                break; // sorted by distance: everything after is farther
            }
            if (dens) {
                int[] b = res.buckets();
                for (int k = 0; k < b.length && drawn < cap; k++) {
                    if (b[k] < threshold) {
                        continue;
                    }
                    int bx = res.bucketX(k), by = res.bucketY(k), bz = res.bucketZ(k);
                    if (by + 8 < lowY || by > highY || !Projection.visible(bx, by, bz, bx + 8, by + 8, bz + 8)) {
                        continue;
                    }
                    float strength = Math.min(1f, b[k] / (float) (threshold * 3));
                    int c = densityColor.argb();
                    r.filledBox(bx, by, bz, bx + 8, by + 8, bz + 8, Renderer2D.alpha(c, (int) (30 + 60 * strength)), xray);
                    r.box(bx, by, bz, bx + 8, by + 8, bz + 8, c, xray);
                    drawn++;
                }
            }
            if (blocks) {
                long[] pos = res.positions();
                byte[] cat = res.categories();
                for (int k = 0; k < pos.length && drawn < cap; k++) {
                    int x = Pos.x(pos[k]), y = Pos.y(pos[k]), z = Pos.z(pos[k]);
                    if (y < lowY || y > highY) {
                        continue;
                    }
                    double dx = x + 0.5 - px, dy = y + 0.5 - py, dz = z + 0.5 - pz;
                    if (dx * dx + dy * dy + dz * dz > rad2 || !Projection.visible(x, y, z, x + 1, y + 1, z + 1)) {
                        continue;
                    }
                    int c = colors[cat[k]];
                    double in = 0.2;
                    if (fill.isOn()) {
                        r.filledBox(x + in, y + in, z + in, x + 1 - in, y + 1 - in, z + 1 - in, Renderer2D.alpha(c, 70), xray);
                    }
                    r.box(x + in, y + in, z + in, x + 1 - in, y + 1 - in, z + 1 - in, c, xray);
                    drawn++;
                }
            }
        }
    }
}
