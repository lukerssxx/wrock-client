package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.ui.Theme;
import wrock.util.Easing;

import java.util.ArrayList;
import java.util.List;

/**
 * A category panel: drag the header to move it, right-click the header (or click the arrow)
 * to collapse, mouse-wheel to scroll a long body. The body is clipped, its height animates, and
 * scrolling is spring-smoothed.
 */
final class Panel {
    static final float WIDTH = 118;
    static final float HEADER = 20;

    final Category category;
    final List<ModuleRow> rows = new ArrayList<>();
    float x;
    float y;
    boolean collapsed;
    private final Animation open;
    private final Animation scroll = Animation.spring(0, 220, 26);
    private float scrollTarget;
    private boolean dragging;
    private double dragDx;
    private double dragDy;
    private float bodyHeight;
    private float maxBody = 300;

    Panel(Category category, List<Module> modules, float x, float y, boolean collapsed) {
        this.category = category;
        this.x = x;
        this.y = y;
        this.collapsed = collapsed;
        this.open = Animation.eased(collapsed ? 0 : 1, 220, Easing.EASE_OUT_CUBIC);
        for (Module m : modules) {
            rows.add(new ModuleRow(m));
        }
    }

    /** Rows matching the current search (all rows when the query is empty). */
    private List<ModuleRow> visibleRows(String query) {
        if (query.isEmpty()) {
            return rows;
        }
        List<ModuleRow> out = new ArrayList<>();
        for (ModuleRow r : rows) {
            r.searchScore = Math.max(FuzzyMatcher.score(query, r.module.name()),
                    r.module.description().toLowerCase().contains(query.toLowerCase()) ? 1 : 0);
            if (r.searchScore > 0) {
                out.add(r);
            }
        }
        out.sort((a, b) -> Integer.compare(b.searchScore, a.searchScore));
        return out;
    }

    boolean hasMatches(String query) {
        return !visibleRows(query).isEmpty();
    }

    void render(GuiGraphics g, int mx, int my, String query, int screenHeight) {
        Theme th = Theme.INSTANCE;
        List<ModuleRow> shown = visibleRows(query);
        if (dragging) {
            x = (float) (mx - dragDx);
            y = (float) (my - dragDy);
        }
        maxBody = Math.max(60, screenHeight - y - HEADER - 8);
        float content = 0;
        for (ModuleRow r : shown) {
            content += r.height();
        }
        float o = open.set(collapsed && query.isEmpty() ? 0 : 1).getFloat();
        bodyHeight = Math.min(content, maxBody) * o;
        scrollTarget = Math.max(0, Math.min(scrollTarget, content - Math.min(content, maxBody)));
        float sc = (float) scroll.set(scrollTarget).get();
        float r = th.rounding();

        Renderer2D.shadow(g, x, y, WIDTH, HEADER + bodyHeight, r, 8, 0x70000000);
        Renderer2D.roundedRect(g, x, y, WIDTH, HEADER + bodyHeight, r, th.panel());
        Renderer2D.roundedGradient(g, x, y, WIDTH, HEADER, r, th.surface(), Renderer2D.mix(th.surface(), th.panel(), 0.5f));
        Renderer2D.rect(g, x, y + HEADER - 1, WIDTH, 1, Renderer2D.alpha(th.accent(), 0xB0));
        int enabled = 0;
        for (ModuleRow row : rows) {
            if (row.module.isEnabled()) {
                enabled++;
            }
        }
        th.font().draw(g, category.displayName(), x + 8, y + 6, Theme.TEXT, false, true);
        String count = enabled + "/" + rows.size();
        th.font().draw(g, count, x + WIDTH - 20 - th.font().width(count), y + 6, Theme.TEXT_FAINT, false);
        th.font().draw(g, o > 0.5f ? "▾" : "▸", x + WIDTH - 12, y + 6, Theme.TEXT_DIM, false);

        if (bodyHeight > 0.5f) {
            Renderer2D.pushScissor(g, x, y + HEADER, WIDTH, bodyHeight);
            float ry = y + HEADER - sc;
            for (ModuleRow row : shown) {
                float rh = row.height();
                if (ry + rh >= y + HEADER && ry <= y + HEADER + bodyHeight) {
                    row.render(g, x, ry, WIDTH, mx, my, !query.isEmpty() && row == shown.get(0));
                }
                ry += rh;
            }
            Renderer2D.popScissor(g);
            if (content > maxBody) {
                float barH = Math.max(12, bodyHeight * (maxBody / content));
                float barY = y + HEADER + (bodyHeight - barH) * (sc / Math.max(1, content - maxBody));
                Renderer2D.roundedRect(g, x + WIDTH - 3, barY, 2, barH, 1, 0x60FFFFFF);
            }
        }
    }

    boolean headerContains(double mx, double my) {
        return mx >= x && mx < x + WIDTH && my >= y && my < y + HEADER;
    }

    boolean bodyContains(double mx, double my) {
        return mx >= x && mx < x + WIDTH && my >= y + HEADER && my < y + HEADER + bodyHeight;
    }

    boolean mouseClicked(double mx, double my, int button, String query) {
        if (headerContains(mx, my)) {
            if (button == 0 && mx < x + WIDTH - 14) {
                dragging = true;
                dragDx = mx - x;
                dragDy = my - y;
            } else {
                collapsed = !collapsed;
            }
            return true;
        }
        if (bodyContains(mx, my)) {
            for (ModuleRow r : visibleRows(query)) {
                if (r.mouseClicked(mx, my, button)) {
                    return true;
                }
            }
            return true;
        }
        return false;
    }

    void mouseReleased() {
        dragging = false;
    }

    boolean mouseScrolled(double mx, double my, double amount) {
        if (!bodyContains(mx, my)) {
            return false;
        }
        scrollTarget -= (float) amount * 24;
        return true;
    }

    boolean isDragging() { return dragging; }

    /** Keeps the header reachable after a resize. */
    void clamp(int screenW, int screenH) {
        x = Math.max(0, Math.min(x, screenW - WIDTH));
        y = Math.max(0, Math.min(y, screenH - HEADER));
    }
}
