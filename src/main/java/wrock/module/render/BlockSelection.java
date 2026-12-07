package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Render3D;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;

/**
 * A custom outline (and optional fill) for the block you're looking at, following the block's
 * real shape (slabs, stairs, fences), in your colors. Can hide vanilla's thin black outline
 * ({@code LevelRendererMixin}).
 */
@Module.Info(name = "BlockSelection", description = "Colored outline and fill for the block you're looking at.",
        category = Category.RENDER, cheat = false)
public final class BlockSelection extends Module {
    private final ColorSetting outline = add(new ColorSetting("Outline", "", 0xFF8B5CF6, true));
    private final BoolSetting fill = add(new BoolSetting("Fill", "Translucent fill", true));
    private final ColorSetting fillColor = add(new ColorSetting("Fill color", "", 0x308B5CF6, true));
    private final BoolSetting exactShape = add(new BoolSetting("Exact shape", "Follow the block's shape instead of a full cube", true));
    private final BoolSetting hideVanilla = add(new BoolSetting("Hide vanilla outline", "", true));

    public BlockSelection() {
        fillColor.visibleWhen(fill::isOn);
    }

    /** @return whether vanilla's block outline should be skipped this frame */
    public boolean hidesVanillaOutline() {
        return isEnabled() && hideVanilla.isOn();
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        if (state.isAir()) {
            return;
        }
        Render3D r = e.renderer();
        VoxelShape shape = exactShape.isOn() ? state.getShape(mc.level, pos) : null;
        if (shape == null || shape.isEmpty()) {
            draw(r, pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
            return;
        }
        for (AABB b : shape.toAabbs()) {
            draw(r, pos.getX() + b.minX, pos.getY() + b.minY, pos.getZ() + b.minZ,
                    pos.getX() + b.maxX, pos.getY() + b.maxY, pos.getZ() + b.maxZ);
        }
    }

    private void draw(Render3D r, double x1, double y1, double z1, double x2, double y2, double z2) {
        double g = 0.002; // just outside the faces, so the outline doesn't flicker against them
        if (fill.isOn()) {
            r.filledBox(x1 - g, y1 - g, z1 - g, x2 + g, y2 + g, z2 + g, fillColor.argb(), false);
        }
        r.box(x1 - g, y1 - g, z1 - g, x2 + g, y2 + g, z2 + g, outline.argb(), false);
    }
}
