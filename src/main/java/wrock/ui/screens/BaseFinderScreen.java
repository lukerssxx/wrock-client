package wrock.ui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import wrock.core.WrockClient;
import wrock.core.social.Waypoint;
import wrock.module.render.BaseFinder;
import wrock.render.Renderer2D;
import wrock.scan.BaseScan;
import wrock.ui.Theme;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * BaseFinder's ranked chunk list: rank, center coordinates, distance, score, the strongest
 * indicators, and a "Waypoint" button that saves the chunk center to the current world's
 * waypoints. Refreshes once a second; scrollable.
 */
public final class BaseFinderScreen extends Screen {
    private static final float ROW = 24;
    private List<BaseFinder.Entry> entries = List.of();
    private final Set<Long> added = new HashSet<>();
    private long lastRefresh;
    private float scroll;
    private float lx, ly, lw, lh;

    public BaseFinderScreen() {
        super(Component.literal("BaseFinder"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void refresh() {
        long now = System.currentTimeMillis();
        if (now - lastRefresh > 1000) {
            lastRefresh = now;
            entries = WrockClient.get().modules().get(BaseFinder.class).ranked();
        }
    }

    private static String summary(BaseScan.Result r) {
        StringBuilder sb = new StringBuilder();
        String[][] parts = {
                {"STORAGE", "storage"}, {"BED", "beds"}, {"WORKSTATION", "workstations"}, {"CONCRETE", "concrete"},
                {"GLASS", "glass"}, {"DOOR", "doors"}, {"LIGHT", "lights"}, {"BUILDING", "building"}};
        for (String[] p : parts) {
            int c = r.count(BaseScan.Indicator.valueOf(p[0]));
            if (c > 0) {
                if (!sb.isEmpty()) {
                    sb.append(" · ");
                }
                sb.append(c).append(' ').append(p[1]);
            }
        }
        boolean natural = r.count(BaseScan.Indicator.MARKER_BELL) > 0 || r.count(BaseScan.Indicator.MARKER_SPAWNER) > 0
                || (r.count(BaseScan.Indicator.MARKER_RAIL) > 0 && r.count(BaseScan.Indicator.MARKER_COBWEB) > 0);
        if (natural) {
            sb.append("  (natural structure?)");
        }
        return sb.toString();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        refresh();
        Theme th = Theme.INSTANCE;
        lw = Math.min(520, width - 40);
        lx = (width - lw) / 2;
        ly = 48;
        lh = height - ly - 20;
        th.font().draw(g, "BaseFinder", lx, 16, Theme.TEXT, false, true);
        boolean on = WrockClient.get().modules().get(BaseFinder.class).isEnabled();
        th.font().draw(g, on ? entries.size() + " scored chunks · best first · heuristic, not proof"
                : "BaseFinder is off. Enable it to scan loaded chunks.", lx, 29, on ? Theme.TEXT_DIM : Theme.WARNING, false);
        Renderer2D.roundedRect(g, lx - 4, ly - 4, lw + 8, lh + 8, th.rounding() + 1, th.panel());
        float content = entries.size() * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, content - lh)));
        Renderer2D.pushScissor(g, lx - 4, ly - 2, lw + 8, lh + 4);
        float y = ly - scroll;
        for (int i = 0; i < entries.size(); i++, y += ROW) {
            if (y + ROW < ly || y > ly + lh) {
                continue;
            }
            BaseFinder.Entry e = entries.get(i);
            long key = ((long) e.chunkX() << 32) ^ (e.chunkZ() & 0xFFFFFFFFL);
            th.font().draw(g, "#" + (i + 1), lx + 4, y + 3, th.accent(), false, true);
            th.font().draw(g, String.format(Locale.ROOT, "%d, %d", e.blockX(), e.blockZ()), lx + 34, y + 3, Theme.TEXT, false);
            th.font().draw(g, String.format(Locale.ROOT, "%.0f m", e.distance()), lx + 120, y + 3, Theme.TEXT_DIM, false);
            th.font().draw(g, String.format(Locale.ROOT, "score %.1f", e.result().score()), lx + 170, y + 3, Theme.WARNING, false);
            th.font().draw(g, th.font().ellipsize(summary(e.result()), (int) lw - 120), lx + 34, y + 13, Theme.TEXT_FAINT, false);
            boolean done = added.contains(key);
            boolean hover = inButton(mx, my, y);
            Renderer2D.roundedRect(g, lx + lw - 74, y + 3, 70, 15, th.rounding(), done ? Renderer2D.alpha(Theme.SUCCESS, 0x40) : hover ? th.accent() : th.surface());
            th.font().drawCentered(g, done ? "Added ✓" : "Waypoint", lx + lw - 39, y + 7, done ? Theme.SUCCESS : hover ? 0xFF0B0B10 : Theme.TEXT, false);
        }
        Renderer2D.popScissor(g);
        super.render(g, mx, my, pt);
    }

    private boolean inButton(double mx, double my, float rowY) {
        return mx >= lx + lw - 74 && mx < lx + lw - 4 && my >= rowY + 3 && my < rowY + 18 && my >= ly && my < ly + lh;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        float y = ly - scroll;
        for (BaseFinder.Entry e : entries) {
            if (inButton(ev.x(), ev.y(), y)) {
                var env = new wrock.core.MinecraftEnvironment(WrockClient.get().gate());
                String world = env.worldKey();
                if (world != null) {
                    Waypoint w = WrockClient.get().waypoints().add("base_" + e.blockX() + "_" + e.blockZ(), world, env.dimension(),
                            e.blockX(), e.result().centerY() + 1, e.blockZ());
                    if (w != null || WrockClient.get().waypoints().get(world, "base_" + e.blockX() + "_" + e.blockZ()) != null) {
                        added.add(((long) e.chunkX() << 32) ^ (e.chunkZ() & 0xFFFFFFFFL));
                    }
                }
                return true;
            }
            y += ROW;
        }
        return super.mouseClicked(ev, dbl);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (float) v * 24;
        return true;
    }
}
