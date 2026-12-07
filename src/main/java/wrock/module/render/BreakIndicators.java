package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.BlockDestructionProgress;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.mixin.LevelRendererAccessor;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Projection;
import wrock.render.Render3D;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;

/**
 * Shows how far along each block being broken is (yours and other players'): a fill that rises
 * up the block's sides as the break progresses, shifting from green to red. Reads vanilla's own
 * break-progress list, the one that draws the cracks.
 */
@Module.Info(name = "BreakIndicators", description = "Shows break progress on blocks being mined.",
        category = Category.RENDER, cheat = false)
public final class BreakIndicators extends Module {
    private final BoolSetting own = add(new BoolSetting("Your own", "Also show blocks you're breaking", true));
    private final BoolSetting throughWalls = add(new BoolSetting("Through walls", "", false));

    @Subscribe
    private void on3D(Render3DEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        Render3D r = e.renderer();
        boolean xray = throughWalls.isOn();
        for (var entry : ((LevelRendererAccessor) mc.levelRenderer).wrock$destroyingBlocks().int2ObjectEntrySet()) {
            if (!own.isOn() && entry.getIntKey() == mc.player.getId()) {
                continue;
            }
            BlockDestructionProgress progress = entry.getValue();
            BlockPos pos = progress.getPos();
            if (!Projection.visible(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1)) {
                continue;
            }
            float f = fraction(progress.getProgress());
            int color = Renderer2D.mix(0xFF34D399, 0xFFF87171, f);
            // Drawn just outside the block's faces: anything inside a solid block is hidden by the
            // depth test. The fill rises up the sides like a progress bar.
            double g = 0.004;
            double x1 = pos.getX() - g, y1 = pos.getY() - g, z1 = pos.getZ() - g;
            double x2 = pos.getX() + 1 + g, y2 = pos.getY() + 1 + g, z2 = pos.getZ() + 1 + g;
            r.filledBox(x1, y1, z1, x2, y1 + (y2 - y1) * f, z2, Renderer2D.alpha(color, 90), xray);
            r.box(x1, y1, z1, x2, y2, z2, color, xray);
        }
    }

    /** @return 0-1 break progress for vanilla's stage (0-9; 10+ means done or cancelled) */
    static float fraction(int stage) {
        return Math.max(0, Math.min(10, stage + 1)) / 10f;
    }
}
