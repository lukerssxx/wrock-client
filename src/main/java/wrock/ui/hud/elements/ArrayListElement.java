package wrock.ui.hud.elements;

import net.minecraft.client.gui.GuiGraphics;
import wrock.core.WrockClient;
import wrock.module.Module;
import wrock.render.Animation;
import wrock.render.Renderer2D;
import wrock.setting.BoolSetting;
import wrock.ui.Theme;
import wrock.ui.hud.HudElement;
import wrock.ui.hud.HudLayout;
import wrock.util.Easing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Enabled modules, widest first. A newly enabled module slides in from the anchored edge and
 * fades in; a disabled one slides out, and the rows below glide up instead of jumping (each
 * row's height is scaled by its animation progress). Colors run from accent to accent 2 down the
 * list. Mirrors to left alignment when anchored on the left.
 *
 * <p>Rows flow around other visible HUD elements: a row that would overlap one (the minimap
 * under the list, say) continues just below it, so a long list never hides or is hidden by
 * another element.</p>
 */
public final class ArrayListElement extends HudElement {
    private static final float LINE = 11;
    private final BoolSetting background = add(new BoolSetting("Background", "Dark backing per line", true));
    private final BoolSetting bar = add(new BoolSetting("Side bar", "Accent bar on the anchored edge", true));
    private final BoolSetting suffixes = add(new BoolSetting("Suffixes", "Show module modes", true));
    private final Map<Module, Animation> anims = new HashMap<>();
    private final List<Module> shown = new ArrayList<>();
    private final java.util.Comparator<Module> byWidth = (a, b) -> {
        int c = Float.compare(lineWidth(b), lineWidth(a));
        return c != 0 ? c : a.name().compareTo(b.name());
    };
    private long lastUpdateNanos;
    private float[] obstacles = new float[0];
    private int obstacleCount;
    /** Extra height the last layout added by flowing past other elements. */
    private float flowExtra;

    public ArrayListElement() {
        super("arraylist", "Module list", HudLayout.Anchor.TOP_RIGHT, -2, 2, true);
    }

    @Override
    public boolean flowsAroundOthers() {
        return true;
    }

    @Override
    public void setObstacles(float[] localRects, int count) {
        obstacles = localRects;
        obstacleCount = count;
    }

    private float lineWidth(Module m) {
        String suffix = suffixes.isOn() ? m.suffix() : null;
        return font().width(m.name()) + (suffix == null ? 0 : 4 + font().width(suffix)) + 8;
    }

    /** Updates targets and the visible list; rows stay until their slide-out finishes. */
    private void update() {
        long now = System.nanoTime();
        if (now - lastUpdateNanos < 1_000_000) {
            return; // once per frame: width/height/render all call this
        }
        lastUpdateNanos = now;
        for (Module m : WrockClient.get().modules().all()) {
            boolean on = m.isEnabled() && !m.isHidden();
            Animation a = anims.get(m);
            if (a == null) {
                if (!on) {
                    continue;
                }
                a = Animation.eased(0, 260, Easing.EASE_OUT_CUBIC);
                anims.put(m, a);
            }
            a.set(on ? 1 : 0);
            if (on && !shown.contains(m)) {
                shown.add(m);
            }
        }
        for (int i = shown.size() - 1; i >= 0; i--) {
            Animation a = anims.get(shown.get(i));
            if (a.target() == 0 && a.isDone()) {
                shown.remove(i);
            }
        }
        shown.sort(byWidth);
    }

    private static final String PLACEHOLDER = "(enable a module)";

    @Override
    public float width() {
        update();
        if (shown.isEmpty()) {
            return font().width(PLACEHOLDER) + 4; // editor placeholder must fit inside the box
        }
        float w = 40;
        for (Module m : shown) {
            w = Math.max(w, lineWidth(m) + 2);
        }
        return w;
    }

    @Override
    public float height() {
        float h = 0;
        for (Module m : shown) {
            h += LINE * anims.get(m).getFloat();
        }
        return Math.max(LINE, h + flowExtra);
    }

    @Override
    public void render(GuiGraphics g, float partialTick, boolean editor) {
        update();
        Theme th = theme();
        if (shown.isEmpty() && editor) {
            font().draw(g, PLACEHOLDER, 2, 2, Theme.TEXT_FAINT, true);
            return;
        }
        float total = width();
        boolean right = alignRight();
        float y = 0;
        float extra = 0;
        int n = shown.size();
        for (int i = 0; i < n; i++) {
            Module m = shown.get(i);
            float t = anims.get(m).getFloat();
            if (t <= 0.01f) {
                continue;
            }
            float lw = lineWidth(m);
            float slide = (1 - t) * (lw + 6);
            float x = right ? total - lw + slide : -slide;
            int color = Renderer2D.mix(th.accent(), th.accent2(), n <= 1 ? 0 : i / (float) (n - 1));
            float h = LINE * t;
            // Bar and row together, in local x: continue below anything this row would cover.
            float x0 = right ? x : x - 2;
            float x1 = right ? total + 2 : x + lw;
            float flowed = HudLayout.flow(y, h, x0, x1, obstacles, obstacleCount, 1);
            extra += flowed - y;
            y = flowed;
            if (background.isOn()) {
                Renderer2D.rect(g, x, y, lw, h, Renderer2D.fade(0xA0101014, t));
            }
            if (bar.isOn()) {
                Renderer2D.rect(g, right ? total : x - 2, y, 2, h, Renderer2D.fade(color, t));
            }
            font().draw(g, m.name(), x + 4, y + 2, Renderer2D.fade(color, t), !background.isOn());
            String suffix = suffixes.isOn() ? m.suffix() : null;
            if (suffix != null) {
                font().draw(g, suffix, x + 8 + font().width(m.name()), y + 2, Renderer2D.fade(Theme.TEXT_DIM, t), !background.isOn());
            }
            y += h;
        }
        flowExtra = extra;
    }
}
