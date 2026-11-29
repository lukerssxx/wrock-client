package wrock.ui.screens;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import wrock.core.WrockClient;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.util.Profiler;

import java.util.List;
import java.util.Locale;

/**
 * The profiler debug screen ({@code .profiler}): every timed section (module ticks, each module
 * event handler, the 3D overlay pass) with calls per second, average and slowest call, and
 * average cost per frame. Sections over the 1.0 ms budget, per call or per frame, are flagged.
 * Refreshes twice a second; scrollable. The profiler can be paused from here.
 */
public final class ProfilerScreen extends Screen {
    private static final float ROW = 13;
    private List<Profiler.Section> sections = List.of();
    private long lastRefresh;
    private float scroll;
    private float lx, ly, lw, lh;
    private int fps = 1;

    public ProfilerScreen() {
        super(Component.literal("Wrock profiler"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** @return average ms per frame a section costs (calls in the last second spread over its frames) */
    static double perFrameMs(Profiler.Section s, int fps) {
        return s.avgMs() * s.calls() / Math.max(1, fps);
    }

    private void refresh() {
        long now = System.currentTimeMillis();
        if (now - lastRefresh > 500) {
            lastRefresh = now;
            fps = Math.max(1, Minecraft.getInstance().getFps());
            List<Profiler.Section> snap = new java.util.ArrayList<>(WrockClient.get().profiler().snapshot());
            snap.sort((a, b) -> Double.compare(perFrameMs(b, fps), perFrameMs(a, fps)));
            sections = snap;
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        refresh();
        Theme th = Theme.INSTANCE;
        Profiler prof = WrockClient.get().profiler();
        lw = Math.min(560, width - 40);
        lx = (width - lw) / 2;
        ly = 64;
        lh = height - ly - 20;
        th.font().draw(g, "Profiler", lx, 10, Theme.TEXT, false, true);
        long flagged = sections.stream().filter(s -> s.overBudget() || perFrameMs(s, fps) > Profiler.BUDGET_MS).count();
        th.font().draw(g, String.format(Locale.ROOT, "%d sections · %d FPS · budget %.1f ms per call or per frame · %s",
                        sections.size(), fps, Profiler.BUDGET_MS, flagged == 0 ? "all within budget" : flagged + " over budget"),
                lx, 24, flagged == 0 ? Theme.TEXT_DIM : Theme.WARNING, false);
        // Everything Wrock did per frame, against the frame's own time.
        double total = prof.totalMsPerSecond() / fps;
        double frameMs = 1000.0 / fps;
        th.font().draw(g, String.format(Locale.ROOT, "Wrock total: %.2f ms per frame of %.1f ms (%.1f%% of frame time)",
                total, frameMs, 100 * total / frameMs), lx, 37, Theme.TEXT_DIM, false);
        // Pause / resume.
        boolean on = prof.isEnabled();
        boolean hover = inToggle(mx, my);
        Renderer2D.roundedRect(g, lx + lw - 70, 12, 70, 15, th.rounding(), hover ? th.accent() : th.surface());
        th.font().drawCentered(g, on ? "Pause" : "Resume", lx + lw - 35, 16, hover ? 0xFF0B0B10 : Theme.TEXT, false);

        float[] col = {lx + 4, lx + lw - 250, lx + lw - 190, lx + lw - 130, lx + lw - 66};
        String[] head = {"Section", "calls/s", "avg ms", "max ms", "ms/frame"};
        for (int i = 0; i < head.length; i++) {
            th.font().draw(g, head[i], col[i], 50, Theme.TEXT_FAINT, false);
        }
        Renderer2D.roundedRect(g, lx - 4, ly - 4, lw + 8, lh + 8, th.rounding() + 1, th.panel());
        float content = sections.size() * ROW;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, content - lh)));
        Renderer2D.pushScissor(g, lx - 4, ly - 2, lw + 8, lh + 4);
        float y = ly - scroll;
        for (Profiler.Section s : sections) {
            if (y + ROW >= ly && y <= ly + lh) {
                double frame = perFrameMs(s, fps);
                boolean over = s.overBudget() || frame > Profiler.BUDGET_MS;
                int c = over ? Theme.ERROR : Theme.TEXT;
                // Cost bar: per-frame time against the budget.
                float frac = (float) Math.min(1, frame / Profiler.BUDGET_MS);
                Renderer2D.rect(g, lx, y + ROW - 2, (lw - 4) * frac, 1, Renderer2D.alpha(over ? Theme.ERROR : th.accent(), 0x90));
                th.font().draw(g, th.font().ellipsize(s.name(), (int) (col[1] - col[0] - 8)), col[0], y + 2, c, false);
                th.font().draw(g, Long.toString(s.calls()), col[1], y + 2, Theme.TEXT_DIM, false);
                th.font().draw(g, String.format(Locale.ROOT, "%.3f", s.avgMs()), col[2], y + 2, s.overBudget() ? Theme.ERROR : Theme.TEXT_DIM, false);
                th.font().draw(g, String.format(Locale.ROOT, "%.3f", s.maxMs()), col[3], y + 2, Theme.TEXT_DIM, false);
                th.font().draw(g, String.format(Locale.ROOT, "%.3f", frame), col[4], y + 2, frame > Profiler.BUDGET_MS ? Theme.ERROR : Theme.TEXT_DIM, false);
            }
            y += ROW;
        }
        if (sections.isEmpty()) {
            th.font().drawCentered(g, "No data yet: enable some modules, then wait a second.", lx + lw / 2, ly + 8, Theme.TEXT_FAINT, false);
        }
        Renderer2D.popScissor(g);
        super.render(g, mx, my, pt);
    }

    private boolean inToggle(double mx, double my) {
        return mx >= lx + lw - 70 && mx < lx + lw && my >= 12 && my < 27;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        if (inToggle(ev.x(), ev.y())) {
            Profiler p = WrockClient.get().profiler();
            p.setEnabled(!p.isEnabled());
            return true;
        }
        return super.mouseClicked(ev, dbl);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (float) v * ROW * 3;
        return true;
    }
}
