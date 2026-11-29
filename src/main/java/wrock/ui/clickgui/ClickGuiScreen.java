package wrock.ui.clickgui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import wrock.module.Category;
import wrock.module.Module;
import wrock.module.ModuleManager;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.ui.GuiStateStore;
import wrock.ui.Theme;
import wrock.util.Easing;

import java.util.ArrayList;
import java.util.List;

/**
 * The ClickGUI (Right Shift by default).
 *
 * <ul>
 *   <li>One {@link Panel} per non-empty category. Positions and collapse state persist in
 *   {@code gui.json}.</li>
 *   <li>Type anywhere to search (fuzzy). Matching modules show in every panel, best first, and
 *   empty panels hide. Esc clears the search, then closes.</li>
 *   <li>Opens with a short fade and scale. Blur follows the theme.</li>
 *   <li>Hovering a module shows its description at the bottom.</li>
 * </ul>
 * Doesn't pause singleplayer.
 */
public final class ClickGuiScreen extends Screen {
    private static final int ESCAPE = 256;
    private final ModuleManager modules;
    private final GuiStateStore store;
    private final int closeKey;
    private final List<Panel> panels = new ArrayList<>();
    private final TextField search = new TextField(32);
    private final Animation openAnim = Animation.eased(0, 220, Easing.EASE_OUT_CUBIC);
    private String hoveredDescription;

    public ClickGuiScreen(ModuleManager modules, GuiStateStore store, int closeKey) {
        super(Component.literal("Wrock ClickGUI"));
        this.modules = modules;
        this.store = store;
        this.closeKey = closeKey;
        // Saved panels keep their place unless it lands on another saved panel (layouts saved by
        // builds that stacked a new category on an existing one); new panels (a category that just
        // got its first module, or a first run) take the first top-row slot nothing occupies.
        java.util.List<float[]> taken = new java.util.ArrayList<>();
        java.util.Map<Category, float[]> savedAt = new java.util.EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            GuiStateStore.PanelState s = store.panel(c.name());
            if (s == null || modules.byCategory(c).isEmpty()) {
                continue;
            }
            float x = s.x();
            if (overlaps(taken, x, s.y(), Panel.WIDTH)) {
                x = freeSlot(taken, DEFAULT_X, s.y(), Panel.WIDTH + 8, Panel.WIDTH);
            }
            float[] at = {x, s.y()};
            taken.add(at);
            savedAt.put(c, at);
        }
        for (Category c : Category.values()) {
            List<Module> list = modules.byCategory(c);
            if (list.isEmpty()) {
                continue;
            }
            GuiStateStore.PanelState s = store.panel(c.name());
            if (s != null) {
                float[] at = savedAt.get(c);
                panels.add(new Panel(c, list, at[0], at[1], s.collapsed()));
            } else {
                float x = freeSlot(taken, DEFAULT_X, DEFAULT_Y, Panel.WIDTH + 8, Panel.WIDTH);
                taken.add(new float[]{x, DEFAULT_Y});
                panels.add(new Panel(c, list, x, DEFAULT_Y, false));
            }
        }
        search.setFocused(true);
        openAnim.set(1);
    }

    static final float DEFAULT_X = 10;
    static final float DEFAULT_Y = 34;

    /**
     * @return the first x (from {@code start}, in steps of {@code step}) where a panel of
     *         {@code width} at row {@code y} doesn't overlap any panel already at that row
     *         ({@code taken} holds {x, y} of panel corners; panels lower down don't block the top row)
     */
    static float freeSlot(List<float[]> taken, float start, float y, float step, float width) {
        float x = start;
        for (int guard = 0; guard < 64 && overlaps(taken, x, y, width); guard++) {
            x += step;
        }
        return x;
    }

    /** @return whether a panel at (x, y) would sit on one in {@code taken} (same row, x ranges overlapping) */
    static boolean overlaps(List<float[]> taken, float x, float y, float width) {
        for (float[] t : taken) {
            if (Math.abs(t[1] - y) < 24 && t[0] < x + width && x < t[0] + width) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void init() {
        for (Panel p : panels) {
            p.clamp(width, height);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = openAnim.getFloat();
        if (Theme.INSTANCE.blur() && minecraft != null && minecraft.level != null) {
            g.blurBeforeThisStratum();
        }
        Renderer2D.rect(g, 0, 0, width, height, Renderer2D.fade(0x70000000, t));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Theme th = Theme.INSTANCE;
        float t = openAnim.getFloat();
        float scale = 0.96f + 0.04f * t;
        g.pose().pushMatrix();
        g.pose().translate(width / 2f, height / 2f);
        g.pose().scale(scale, scale);
        g.pose().translate(-width / 2f, -height / 2f + (1 - t) * 8);
        // Mouse in panel space (inverse of the open-animation transform).
        int mx = (int) ((mouseX - width / 2f) / scale + width / 2f);
        int my = (int) ((mouseY - height / 2f - (1 - t) * 8 * scale) / scale + height / 2f);

        String query = search.text().trim();
        hoveredDescription = null;
        for (Panel p : panels) {
            if (!query.isEmpty() && !p.hasMatches(query)) {
                continue;
            }
            p.render(g, mx, my, query, height);
            if (!p.isDragging() && p.bodyContains(mx, my)) {
                for (ModuleRow r : p.rows) {
                    if (r.headerHovered(mx, my)) {
                        hoveredDescription = r.module.description();
                    }
                }
            }
        }
        g.pose().popMatrix();

        // Search bar (top center, not scaled).
        float sw = 180;
        float sx = width / 2f - sw / 2;
        search.render(g, sx, 8, sw, 16, "Search modules... (just type)", 0x30FFFFFF);
        // "Edit HUD" button, bottom-left.
        boolean hudHover = inHudButton(mouseX, mouseY);
        Renderer2D.roundedRect(g, 8, height - 24, 62, 16, th.rounding(), hudHover ? th.accent() : th.surface());
        th.font().drawCentered(g, "Edit HUD", 39, height - 20, hudHover ? 0xFF0B0B10 : Theme.TEXT, false);
        if (hoveredDescription != null && !hoveredDescription.isEmpty()) {
            String d = hoveredDescription;
            float dw = th.font().width(d) + 14;
            Renderer2D.roundedRect(g, width / 2f - dw / 2, height - 22, dw, 16, th.rounding(), th.surface());
            th.font().drawCentered(g, d, width / 2f, height - 18, Theme.TEXT_DIM, false);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private boolean inHudButton(double mx, double my) {
        return mx >= 8 && mx < 70 && my >= height - 24 && my < height - 8;
    }

    // ---- input (coordinates converted into panel space) ----

    private double px(double mouseX) {
        float scale = 0.96f + 0.04f * openAnim.getFloat();
        return (mouseX - width / 2f) / scale + width / 2f;
    }

    private double py(double mouseY) {
        float t = openAnim.getFloat();
        float scale = 0.96f + 0.04f * t;
        return (mouseY - height / 2f - (1 - t) * 8 * scale) / scale + height / 2f;
    }

    private Iterable<Widget> allWidgets() {
        List<Widget> out = new ArrayList<>();
        for (Panel p : panels) {
            for (ModuleRow r : p.rows) {
                if (r.isExpanded()) {
                    out.addAll(r.widgets());
                }
            }
        }
        return out;
    }

    private Widget keyboardWidget() {
        for (Widget w : allWidgets()) {
            if (w.wantsKeyboard()) {
                return w;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        double mx = px(e.x());
        double my = py(e.y());
        if (search.contains(e.x(), e.y())) {
            search.setFocused(true);
            return true;
        }
        if (inHudButton(e.x(), e.y())) {
            onClose();
            minecraft.setScreen(new wrock.ui.hud.HudEditorScreen(wrock.core.WrockClient.get().hud()));
            return true;
        }
        for (Widget w : allWidgets()) {
            w.unfocus();
        }
        String query = search.text().trim();
        // Topmost panel first (last drawn), and bring the clicked panel to the front.
        for (int i = panels.size() - 1; i >= 0; i--) {
            Panel p = panels.get(i);
            if (!query.isEmpty() && !p.hasMatches(query)) {
                continue;
            }
            if (p.mouseClicked(mx, my, e.button(), query)) {
                panels.remove(i);
                panels.add(p);
                return true;
            }
        }
        return super.mouseClicked(e, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        double mx = px(e.x());
        double my = py(e.y());
        for (Panel p : panels) {
            p.mouseReleased();
        }
        for (Widget w : allWidgets()) {
            w.mouseReleased(mx, my, e.button());
        }
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        double mx = px(e.x());
        double my = py(e.y());
        for (Widget w : allWidgets()) {
            w.mouseDragged(mx, my);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double h, double v) {
        double mx = px(mouseX);
        double my = py(mouseY);
        for (Widget w : allWidgets()) {
            if (w.mouseScrolled(mx, my, v)) {
                return true;
            }
        }
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (panels.get(i).mouseScrolled(mx, my, v)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        Widget focused = keyboardWidget();
        if (focused != null) {
            focused.keyPressed(e.key(), e.modifiers());
            return true;
        }
        if (e.key() == ESCAPE) {
            if (!search.text().isEmpty()) {
                search.setText("");
                return true;
            }
            onClose();
            return true;
        }
        if (e.key() == closeKey) {
            onClose();
            return true;
        }
        if (search.keyPressed(e.key(), e.modifiers())) {
            search.setFocused(true);
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        Widget focused = keyboardWidget();
        if (focused != null) {
            return focused.charTyped(e.codepointAsString());
        }
        search.setFocused(true);
        return search.charTyped(e.codepointAsString());
    }

    @Override
    public void onClose() {
        for (Panel p : panels) {
            store.setPanel(p.category.name(), new GuiStateStore.PanelState(p.x, p.y, p.collapsed));
        }
        super.onClose();
    }
}
