package wrock.module.render;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import wrock.core.WrockClient;
import wrock.render.Projection;
import wrock.render.Render3D;
import wrock.render.Renderer2D;
import wrock.scan.BlockMatchScan;
import wrock.scan.ChunkScanner;
import wrock.scan.Pos;

import java.util.Set;

/**
 * Shared engine for BlockESP and Search: a scan channel matching a block set (published as an
 * immutable identity set, safe for the scan thread), plus nearest-first rendering with optional
 * tracers.
 */
final class BlockMatchRenderer {
    private volatile Set<Block> blocks = Set.of();
    private ChunkScanner<BlockState>.Channel<long[]> channel;
    private ScanView<long[]> view;
    private final String name;
    int found;
    double nearest = -1;

    BlockMatchRenderer(String name) {
        this.name = name;
    }

    ChunkScanner<BlockState>.Channel<long[]> channel() {
        if (channel == null) {
            channel = WrockClient.get().scans().scanner().register(name, s -> blocks.contains(s.getBlock()),
                    src -> BlockMatchScan.scan(src, s -> blocks.contains(s.getBlock())));
            view = new ScanView<>(channel);
        }
        return channel;
    }

    /** Sets the target blocks and rescans if active. */
    void setBlocks(Set<Block> set) {
        blocks = set;
        if (channel != null && channel.isActive()) {
            channel.setInterest(s -> blocks.contains(s.getBlock()));
            view.invalidate();
        }
    }

    void activate() { channel().activate(); }
    void deactivate() { channel().deactivate(); }

    /** Re-sorts by distance and refreshes the found/nearest statistics (tick thread). */
    void tick(double radius) {
        if (view == null) {
            return;
        }
        view.maybeSort();
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        int n = 0;
        double best = Double.MAX_VALUE;
        double r2 = radius * radius;
        for (int i = 0; i < view.size(); i++) {
            if (beyond(i, p.getX(), p.getZ(), radius)) {
                break; // nearest-first: every later chunk is farther
            }
            long[] pos = view.get(i);
            if (pos == null || outsideY(pos, p.getY(), radius)) {
                continue;
            }
            for (long q : pos) {
                double dx = Pos.x(q) + 0.5 - p.getX(), dy = Pos.y(q) + 0.5 - p.getY(), dz = Pos.z(q) + 0.5 - p.getZ();
                double d2 = dx * dx + dy * dy + dz * dz;
                if (d2 <= r2) {
                    n++;
                    best = Math.min(best, d2);
                }
            }
        }
        found = n;
        nearest = n == 0 ? -1 : Math.sqrt(best);
    }

    /**
     * Margin for the early exit: the half-diagonal of a chunk (11.32), plus one chunk because
     * the nearest-first order is refreshed once a second and you may have moved since.
     */
    private static final double SORT_SLACK = 11.32 + 16;

    /** @return whether the i-th nearest chunk (and so every later one) is out of horizontal range */
    private boolean beyond(int i, double px, double pz, double radius) {
        long key = view.key(i);
        double dx = ChunkScanner.keyX(key) * 16 + 8 - px;
        double dz = ChunkScanner.keyZ(key) * 16 + 8 - pz;
        double reach = radius + SORT_SLACK;
        return dx * dx + dz * dz > reach * reach;
    }

    /** @return whether all of a chunk's matches are out of vertical range (results are sorted by Y) */
    static boolean outsideY(long[] pos, double py, double radius) {
        return Pos.y(pos[pos.length - 1]) + 1 < py - radius || Pos.y(pos[0]) > py + radius;
    }

    void render(Render3D r, double radius, int color, boolean throughWalls, boolean fill, boolean tracers, int cap) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || view == null) {
            return;
        }
        Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 cp = cam.position();
        Vec3 look = Vec3.directionFromRotation(cam.xRot(), cam.yRot());
        double sx = cp.x + look.x * 0.6, sy = cp.y + look.y * 0.6, sz = cp.z + look.z * 0.6;
        double r2 = radius * radius;
        int drawn = 0;
        for (int i = 0; i < view.size() && drawn < cap; i++) {
            if (beyond(i, p.getX(), p.getZ(), radius)) {
                break;
            }
            long[] pos = view.get(i);
            if (pos == null || outsideY(pos, p.getY(), radius)) {
                continue;
            }
            for (int k = 0; k < pos.length && drawn < cap; k++) {
                int x = Pos.x(pos[k]), y = Pos.y(pos[k]), z = Pos.z(pos[k]);
                double dx = x + 0.5 - p.getX(), dy = y + 0.5 - p.getY(), dz = z + 0.5 - p.getZ();
                if (dx * dx + dy * dy + dz * dz > r2) {
                    continue;
                }
                if (tracers) {
                    r.line(sx, sy, sz, x + 0.5, y + 0.5, z + 0.5, Renderer2D.fade(color, 0.7f), true);
                }
                if (!Projection.visible(x, y, z, x + 1, y + 1, z + 1)) {
                    continue;
                }
                if (fill) {
                    r.filledBox(x, y, z, x + 1, y + 1, z + 1, Renderer2D.alpha(color, 50), throughWalls);
                }
                r.box(x, y, z, x + 1, y + 1, z + 1, color, throughWalls);
                drawn++;
            }
        }
    }
}
