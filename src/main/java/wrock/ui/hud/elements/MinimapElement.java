package wrock.ui.hud.elements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import wrock.render.Renderer2D;
import wrock.setting.NumberSetting;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;

/**
 * North-up top-down map, {@value #SIZE}x{@value #SIZE} blocks around the player, one texel per
 * block, colored like vanilla maps (block map color, shaded by height difference to the block
 * north of it).
 *
 * <p><b>Cost control:</b> a sweep fills {@value #ROWS_PER_TICK} rows per client tick (a full
 * refresh every {@code SIZE/ROWS_PER_TICK} ticks), so no single tick pays for the whole area.</p>
 *
 * <p><b>No tearing:</b> each sweep is centered on wherever the player was when it started, so
 * a half-finished sweep can't be shown together with the previous one. Sweeps write into a
 * back texture, which is uploaded and swapped to the front, with its own origin, only when
 * complete. The front image is shifted by the interpolated player position, so the map scrolls
 * smoothly between swaps. Unloaded chunks draw dark.</p>
 */
public final class MinimapElement extends HudElement {
    static final int SIZE = 96;
    static final int ROWS_PER_TICK = 12;
    private static final Identifier[] TEXTURE_IDS = {
            Identifier.fromNamespaceAndPath("wrock", "minimap_0"),
            Identifier.fromNamespaceAndPath("wrock", "minimap_1")};
    private final NumberSetting size = add(new NumberSetting("Size", "On-screen size in GUI pixels", 80, 48, 160, 4));
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final DynamicTexture[] textures = new DynamicTexture[2];
    /** Index of the texture being shown; the other one is being filled. */
    private int front = -1;
    private int row = SIZE;
    private int originX;
    private int originZ;
    private int frontOriginX;
    private int frontOriginZ;
    private boolean swapPending;

    public MinimapElement() {
        super("minimap", "Minimap", HudLayout.Anchor.TOP_RIGHT, -2, 60, false);
    }

    @Override public float width() { return size.floatValue(); }
    @Override public float height() { return size.floatValue(); }

    private DynamicTexture texture(int i) {
        if (textures[i] == null) {
            textures[i] = new DynamicTexture(() -> "wrock minimap " + i, SIZE, SIZE, true);
            Minecraft.getInstance().getTextureManager().register(TEXTURE_IDS[i], textures[i]);
        }
        return textures[i];
    }

    private int back() {
        return front == 0 ? 1 : 0;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        if (p == null || level == null) {
            return;
        }
        if (swapPending) {
            return; // wait until the render thread has uploaded and swapped the last sweep
        }
        if (row >= SIZE) {
            // Start a new sweep centered on the player.
            row = 0;
            originX = p.getBlockX() - SIZE / 2;
            originZ = p.getBlockZ() - SIZE / 2;
        }
        var img = texture(back()).getPixels();
        int end = Math.min(SIZE, row + ROWS_PER_TICK);
        for (int z = row; z < end; z++) {
            int wz = originZ + z;
            for (int x = 0; x < SIZE; x++) {
                int wx = originX + x;
                img.setPixel(x, z, color(level, wx, wz));
            }
        }
        row = end;
        if (row >= SIZE) {
            swapPending = true;
        }
    }

    private int color(ClientLevel level, int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return 0xFF101014;
        }
        int h = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        pos.set(x, h, z);
        BlockState state = level.getBlockState(pos);
        MapColor mc = state.getMapColor(level, pos);
        if (mc == MapColor.NONE) {
            return 0xFF101014;
        }
        int north = level.hasChunk(x >> 4, (z - 1) >> 4) ? level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z - 1) - 1 : h;
        MapColor.Brightness b = h > north ? MapColor.Brightness.HIGH : h < north ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
        return mc.calculateARGBColor(b) | 0xFF000000;
    }

    @Override
    public void render(GuiGraphics g, float pt, boolean editor) {
        Theme th = theme();
        float s = size.floatValue();
        Renderer2D.shadow(g, 0, 0, s, s, th.rounding(), 4, 0x50000000);
        Renderer2D.roundedRect(g, 0, 0, s, s, th.rounding(), th.panel());
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (swapPending) {
            int b = back();
            texture(b).upload();
            front = b;
            frontOriginX = originX;
            frontOriginZ = originZ;
            swapPending = false;
        }
        if (p != null && front >= 0) {
            Renderer2D.pushScissor(g, 1, 1, s - 2, s - 2);
            g.pose().pushMatrix();
            g.pose().scale(s / SIZE, s / SIZE);
            // Texel i covers world block origin+i, so the player is at texel (px - origin).
            // Shift that point to the middle: translate by SIZE/2 - (px - origin).
            double px = p.xOld + (p.getX() - p.xOld) * pt;
            double pz = p.zOld + (p.getZ() - p.zOld) * pt;
            g.pose().translate((float) (SIZE / 2.0 - (px - frontOriginX)), (float) (SIZE / 2.0 - (pz - frontOriginZ)));
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE_IDS[front], 0, 0, 0, 0, SIZE, SIZE, SIZE, SIZE);
            g.pose().popMatrix();
            Renderer2D.popScissor(g);
            // Player arrow: rotate a small marker by yaw (north-up map).
            g.pose().pushMatrix();
            g.pose().translate(s / 2, s / 2);
            g.pose().rotate((float) Math.toRadians(p.getViewYRot(pt) + 180));
            Renderer2D.rect(g, -0.5f, -4, 1, 4, Theme.TEXT);
            Renderer2D.circle(g, 0, 0, 1.8f, th.accent());
            g.pose().popMatrix();
        } else if (editor) {
            font().drawCentered(g, "Minimap", s / 2, s / 2 - 4, Theme.TEXT_FAINT, false);
        }
        Renderer2D.roundedOutline(g, 0, 0, s, s, th.rounding(), 1, Renderer2D.alpha(th.accent(), 0x90));
        font().draw(g, "N", s / 2 - 2, 2, Theme.TEXT_DIM, true);
    }
}
