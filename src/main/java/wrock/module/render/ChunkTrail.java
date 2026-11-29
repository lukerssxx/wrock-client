package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.event.events.TickEvent;
import wrock.event.events.WorldChangeEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Projection;
import wrock.render.Renderer2D;
import wrock.scan.ChunkScanner;
import wrock.setting.ColorSetting;
import wrock.setting.NumberSetting;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Marks the chunks you've stood in this session, so you can see where you've already explored.
 * Each visited chunk gets a translucent floor tile at your current height. Recent chunks are
 * brighter. Capped (oldest dropped first) and cleared on world change.
 */
@Module.Info(name = "ChunkTrail", description = "Shows the chunks you've already visited.", category = Category.RENDER, cheat = false)
public final class ChunkTrail extends Module {
    private final NumberSetting max = add(new NumberSetting("Max chunks", "", 2000, 100, 20000, 100));
    private final NumberSetting view = add(new NumberSetting("View radius", "Chunks around you to draw", 12, 2, 32, 1));
    private final ColorSetting color = add(new ColorSetting("Color", "", 0xFF60A5FA, true));
    /** Chunk key to packed (visit tick, feet Y); access-ordered, so the least recently visited chunk is evicted first. */
    private final LinkedHashMap<Long, Long> visited = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Long> eldest) {
            return size() > max.intValue();
        }
    };
    private long counter;

    @Subscribe
    private void onWorld(WorldChangeEvent e) {
        visited.clear();
    }

    @Subscribe
    private void onTick(TickEvent.Post e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            visited.put(ChunkScanner.key(p.getBlockX() >> 4, p.getBlockZ() >> 4), pack(++counter, p.getBlockY()));
        }
    }

    /** Visit tick and the feet Y you were at, in one long (the square is drawn on that ground, not at your current height). */
    static long pack(long tick, int y) {
        return (tick << 12) | ((y + 2048) & 0xFFF);
    }

    static long visitTick(long packed) { return packed >>> 12; }

    static int visitY(long packed) { return (int) (packed & 0xFFF) - 2048; }

    @Override
    public String suffix() { return Integer.toString(visited.size()); }

    @Subscribe
    private void on3D(Render3DEvent e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        int pcx = p.getBlockX() >> 4, pcz = p.getBlockZ() >> 4, r = view.intValue();
        for (Map.Entry<Long, Long> en : visited.entrySet()) {
            long v = en.getValue();
            double y = visitY(v) + 0.03;
            int cx = ChunkScanner.keyX(en.getKey()), cz = ChunkScanner.keyZ(en.getKey());
            if (Math.abs(cx - pcx) > r || Math.abs(cz - pcz) > r) {
                continue;
            }
            double x = cx * 16, z = cz * 16;
            if (!Projection.visible(x, y - 1, z, x + 16, y + 1, z + 16)) {
                continue;
            }
            float recency = (float) Math.max(0.2, 1 - (counter - visitTick(v)) / 2400.0);
            e.renderer().flatSquare(x + 0.5, y, z + 0.5, x + 15.5, z + 15.5, Renderer2D.alpha(color.argb(), (int) (25 + 45 * recency)), false);
        }
    }
}
