package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Projection;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.NumberSetting;
import wrock.util.HoleScan;

import java.util.List;

/**
 * Highlights 1x1 holes walled by blast-resistant blocks (bedrock: green, mixed obsidian: yellow).
 * The outline spans floor to opening ("Height") because a 1-deep hole's floor is hidden by its
 * rim from any oblique angle. Re-scanned every 10 ticks in a small box around you (cheap block reads on the client thread).
 */
@Module.Info(name = "HoleESP", description = "Shows safe (blast-proof) 1x1 holes nearby.", category = Category.RENDER)
public final class HoleEsp extends Module {
    private final NumberSetting radius = add(new NumberSetting("Radius", "", 8, 2, 16, 1));
    private final NumberSetting vertical = add(new NumberSetting("Vertical", "", 4, 1, 8, 1));
    private final NumberSetting height = add(new NumberSetting("Height",
            "Outline height; 1 reaches the opening, so it shows from any angle (a flat floor marker is hidden by the rim)",
            1, 0, 2, 0.1));
    private final BoolSetting throughWalls = add(new BoolSetting("Through walls", "Show holes behind blocks", false));
    private final ColorSetting bedrock = add(new ColorSetting("Bedrock color", "", 0xFF34D399, true));
    private final ColorSetting safe = add(new ColorSetting("Obsidian color", "", 0xFFFBBF24, true));
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private List<HoleScan.Hole> holes = List.of();
    private int ticks;

    static int kind(BlockState s) {
        if (s.isAir()) {
            return HoleScan.AIR;
        }
        if (s.is(Blocks.BEDROCK)) {
            return HoleScan.BEDROCK;
        }
        if (s.is(Blocks.OBSIDIAN) || s.is(Blocks.CRYING_OBSIDIAN) || s.is(Blocks.RESPAWN_ANCHOR) || s.is(Blocks.ENDER_CHEST)
                || s.is(Blocks.NETHERITE_BLOCK) || s.is(Blocks.ANCIENT_DEBRIS) || s.is(Blocks.REINFORCED_DEEPSLATE)) {
            return HoleScan.RESISTANT;
        }
        return HoleScan.OTHER;
    }

    @Override
    protected void onTick() {
        if (ticks++ % 10 != 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        holes = HoleScan.scan((x, y, z) -> kind(mc.level.getBlockState(pos.set(x, y, z))),
                p.getBlockX(), p.getBlockY(), p.getBlockZ(), radius.intValue(), vertical.intValue());
    }

    @Override
    public String suffix() { return Integer.toString(holes.size()); }

    @Subscribe
    private void on3D(Render3DEvent e) {
        boolean xray = throughWalls.isOn();
        double lift = Math.max(0.02, height.value());
        for (HoleScan.Hole h : holes) {
            double top = h.y() + lift;
            if (!Projection.visible(h.x(), h.y(), h.z(), h.x() + 1, top, h.z() + 1)) {
                continue;
            }
            int c = h.type() == HoleScan.Type.BEDROCK ? bedrock.argb() : safe.argb();
            e.renderer().flatSquare(h.x(), h.y() + 0.01, h.z(), h.x() + 1, h.z() + 1, Renderer2D.alpha(c, 70), xray);
            if (top > h.y() + 0.05) {
                // Faint walls so the column reads as a volume, plus the floor fill above.
                e.renderer().filledBox(h.x() + 0.002, h.y() + 0.002, h.z() + 0.002, h.x() + 0.998, top, h.z() + 0.998,
                        Renderer2D.alpha(c, 28), xray);
            }
            e.renderer().box(h.x(), h.y(), h.z(), h.x() + 1, top, h.z() + 1, c, xray);
        }
    }
}
