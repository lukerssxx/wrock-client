package wrock.ui.hud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import wrock.render.Renderer2D;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.ui.clickgui.Widget;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Drag-and-drop HUD layout.
 * <ul>
 *   <li><b>Drag</b> an element to move it. It snaps to edges and center lines (guide lines
 *   show), and its anchor is re-chosen from the screen third it ends in.</li>
 *   <li><b>Scroll</b> over an element to scale it (0.5-2.5).</li>
 *   <li><b>Right-click</b> to show or hide it (hidden elements stay editable, dimmed).</li>
 *   <li><b>Click</b> selects it and opens its settings panel (same widgets as the ClickGUI)
 *   on the opposite side of the screen. <b>R</b> resets the selected element.</li>
 *   <li><b>Esc</b> saves and closes.</li>
 * </ul>
 */
public final class HudEditorScreen extends Screen {
    private static final int ESCAPE = 256;
    private static final int KEY_R = 82;
    private static final float PANEL_W = 130;
    private final HudManager hud;
    private final float[] b = new float[4];
    private final Map<HudElement, List<Widget>> widgets = new IdentityHashMap<>();
    private HudElement selected;
    private HudElement dragging;
    private double grabX;
    private double grabY;
    private boolean snapX;
    private boolean snapY;
    private float panelX;
    private float panelY;

    public HudEditorScreen(HudManager hud) {
        super(Component.literal("Wrock HUD editor"));
        this.hud = hud;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Renderer2D.rect(g, 0, 0, width, height, 0x50000000);
        // Thirds grid: shows where the anchor will switch.
        for (int i = 1; i < 3; i++) {
            Renderer2D.rect(g, width * i / 3f, 0, 1, height, 0x14FFFFFF);
            Renderer2D.rect(g, 0, height * i / 3f, width, 1, 0x14FFFFFF);
        }
    }

    private List<Widget> widgetsFor(HudElement e) {
        return widgets.computeIfAbsent(e, k -> {
            List<Widget> list = new ArrayList<>();
            for (Setting<?> s : k.settings()) {
                list.add(Widget.of(s));
            }
            return list;
        });
    }

    private HudElement elementAt(double mx, double my) {
        List<HudElement> all = hud.elements();
        for (int i = all.size() - 1; i >= 0; i--) {
            HudElement e = all.get(i);
            HudManager.bounds(e, width, height, b);
            if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
                return e;
            }
        }
        return null;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Theme th = Theme.INSTANCE;
        if (dragging != null) {
            HudManager.bounds(dragging, width, height, b);
            float[] s = HudLayout.snap((float) (mouseX - grabX), (float) (mouseY - grabY), b[2], b[3], width, height);
            float[] c = HudLayout.clamp(s[0], s[1], b[2], b[3], width, height);
            snapX = s[2] > 0;
            snapY = s[3] > 0;
            HudManager.moveTo(dragging, c[0], c[1], width, height);
        }
        if (dragging != null && snapX) {
            HudManager.bounds(dragging, width, height, b);
            Renderer2D.rect(g, b[0] + b[2] / 2 - 0.5f, 0, 1, height, Renderer2D.alpha(th.accent2(), 0x90));
        }
        if (dragging != null && snapY) {
            HudManager.bounds(dragging, width, height, b);
            Renderer2D.rect(g, 0, b[1] + b[3] / 2 - 0.5f, width, 1, Renderer2D.alpha(th.accent2(), 0x90));
        }
        HudElement hover = dragging != null ? dragging : elementAt(mouseX, mouseY);
        for (HudElement e : hud.elements()) {
            hud.renderOne(g, e, partialTick, width, height, true);
            HudManager.bounds(e, width, height, b);
            if (!e.isVisible()) {
                Renderer2D.rect(g, b[0], b[1], b[2], b[3], 0xA0000000);
                th.font().drawCentered(g, "hidden", b[0] + b[2] / 2, b[1] + b[3] / 2 - 4, Theme.TEXT_FAINT, false);
            }
            int outline = e == selected ? th.accent() : e == hover ? 0xB0FFFFFF : 0x40FFFFFF;
            Renderer2D.roundedOutline(g, b[0] - 1, b[1] - 1, b[2] + 2, b[3] + 2, 2, 1, outline);
            if (e == hover || e == selected) {
                String label = e.name() + "  ·  " + Math.round(e.scale() * 100) + "%";
                float ly = b[1] - 11 < 0 ? b[1] + b[3] + 2 : b[1] - 11;
                th.font().draw(g, label, b[0], ly, Theme.TEXT, true);
            }
        }
        if (selected != null && !selected.settings().isEmpty()) {
            renderSettings(g, mouseX, mouseY);
        }
        String help = "Drag to move · Scroll to scale · Right-click to show/hide · Click for settings · R resets · Esc saves";
        float hw = th.font().width(help) + 12;
        // Top center: the bottom edge is where notifications, armor and the hotbar live.
        Renderer2D.roundedRect(g, width / 2f - hw / 2, 4, hw, 14, th.rounding(), th.surface());
        th.font().drawCentered(g, help, width / 2f, 7, Theme.TEXT_DIM, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderSettings(GuiGraphics g, int mx, int my) {
        Theme th = Theme.INSTANCE;
        HudManager.bounds(selected, width, height, b);
        boolean elementOnLeft = b[0] + b[2] / 2 < width / 2f;
        panelX = elementOnLeft ? width - PANEL_W - 8 : 8;
        panelY = 30;
        List<Widget> list = widgetsFor(selected);
        float h = 18;
        for (Widget w : list) {
            h += w.height();
        }
        Renderer2D.shadow(g, panelX, panelY, PANEL_W, h + 4, th.rounding(), 8, 0x70000000);
        Renderer2D.roundedRect(g, panelX, panelY, PANEL_W, h + 4, th.rounding(), th.panel());
        th.font().draw(g, selected.name(), panelX + 6, panelY + 5, Theme.TEXT, false, true);
        Renderer2D.rect(g, panelX, panelY + 17, PANEL_W, 1, Renderer2D.alpha(th.accent(), 0xB0));
        float y = panelY + 19;
        for (Widget w : list) {
            w.render(g, panelX + 1, y, PANEL_W - 2, mx, my);
            y += w.height();
        }
    }

    private boolean inPanel(double mx, double my) {
        if (selected == null || selected.settings().isEmpty()) {
            return false;
        }
        float h = 22;
        for (Widget w : widgetsFor(selected)) {
            h += w.height();
        }
        return mx >= panelX && mx < panelX + PANEL_W && my >= panelY && my < panelY + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        double mx = e.x();
        double my = e.y();
        if (inPanel(mx, my)) {
            for (Widget w : widgetsFor(selected)) {
                if (w.mouseClicked(mx, my, e.button())) {
                    break;
                }
            }
            return true;
        }
        HudElement hit = elementAt(mx, my);
        if (hit == null) {
            selected = null;
            return true;
        }
        if (e.button() == 1) {
            HudManager.setVisible(hit, !hit.isVisible());
            hud.save(hit);
            return true;
        }
        selected = hit;
        dragging = hit;
        HudManager.bounds(hit, width, height, b);
        grabX = mx - b[0];
        grabY = my - b[1];
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (dragging != null) {
            hud.save(dragging);
            dragging = null;
            snapX = snapY = false;
        }
        if (selected != null) {
            for (Widget w : widgetsFor(selected)) {
                w.mouseReleased(e.x(), e.y(), e.button());
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (selected != null && dragging == null) {
            for (Widget w : widgetsFor(selected)) {
                w.mouseDragged(e.x(), e.y());
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (inPanel(mx, my)) {
            for (Widget w : widgetsFor(selected)) {
                if (w.mouseScrolled(mx, my, v)) {
                    return true;
                }
            }
            return true;
        }
        HudElement hit = elementAt(mx, my);
        if (hit != null) {
            // Keep the element's center under the cursor while scaling.
            HudManager.bounds(hit, width, height, b);
            float cx = b[0] + b[2] / 2;
            float cy = b[1] + b[3] / 2;
            HudManager.setScale(hit, hit.scale() + (float) Math.signum(v) * 0.1f);
            HudManager.bounds(hit, width, height, b);
            float[] c = HudLayout.clamp(cx - b[2] / 2, cy - b[3] / 2, b[2], b[3], width, height);
            HudManager.moveTo(hit, c[0], c[1], width, height);
            hud.save(hit);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (selected != null) {
            for (Widget w : widgetsFor(selected)) {
                if (w.wantsKeyboard()) {
                    w.keyPressed(e.key(), e.modifiers());
                    return true;
                }
            }
        }
        if (e.key() == ESCAPE) {
            onClose();
            return true;
        }
        if (e.key() == KEY_R && selected != null) {
            selected.resetLayout();
            hud.save(selected);
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (selected != null) {
            for (Widget w : widgetsFor(selected)) {
                if (w.wantsKeyboard()) {
                    return w.charTyped(e.codepointAsString());
                }
            }
        }
        return false;
    }

    @Override
    public void onClose() {
        hud.saveAll();
        super.onClose();
    }
}
