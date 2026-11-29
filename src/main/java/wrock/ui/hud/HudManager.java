package wrock.ui.hud;

import net.minecraft.client.gui.GuiGraphics;
import wrock.setting.Setting;
import wrock.ui.GuiStateStore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Owns the HUD elements: draws them (position and scale applied here), ticks them, and keeps
 * their layout and settings in {@code gui.json}.
 */
public final class HudManager {
    private final GuiStateStore store;
    private final List<HudElement> elements = new ArrayList<>();
    private final float[] bounds = new float[4];

    public HudManager(GuiStateStore store) {
        this.store = store;
    }

    public void register(HudElement e) {
        elements.add(e);
        for (Setting<?> s : e.settings()) {
            s.onChange((o, n) -> save(e));
        }
    }

    public List<HudElement> elements() { return Collections.unmodifiableList(elements); }

    /** Applies the saved layout (call after the config has loaded). */
    public void load() {
        for (HudElement e : elements) {
            var saved = store.hudElement(e.id());
            if (saved != null) {
                e.load(saved);
            }
        }
    }

    public void save(HudElement e) {
        store.setHudElement(e.id(), e.save());
    }

    public void saveAll() {
        elements.forEach(this::save);
    }

    public void tick() {
        for (HudElement e : elements) {
            if (e.visible) {
                e.tick();
            }
        }
    }

    /** Draws every visible element (the in-game pass). */
    public void render(GuiGraphics g, float partialTick, int screenW, int screenH) {
        for (HudElement e : elements) {
            if (e.visible) {
                renderOne(g, e, partialTick, screenW, screenH, false);
            }
        }
        for (HudElement e : elements) {
            if (e.visible) {
                e.renderOverlay(g);
            }
        }
    }

    /** Draws one element at its layout position. */
    public void renderOne(GuiGraphics g, HudElement e, float partialTick, int screenW, int screenH, boolean editor) {
        if (e.flowsAroundOthers()) {
            fillObstacles(e, screenW, screenH, editor);
        }
        float[] b = bounds(e, screenW, screenH, bounds);
        g.pose().pushMatrix();
        g.pose().translate(b[0], b[1]);
        g.pose().scale(e.scale, e.scale);
        e.render(g, partialTick, editor);
        g.pose().popMatrix();
    }

    private float[] obstacles = new float[64];
    private final float[] other = new float[4];
    private final float[] ownBounds = new float[4];

    /** Gives {@code e} the bounds of every other visible element, in its local (unscaled) coordinates. */
    private void fillObstacles(HudElement e, int screenW, int screenH, boolean editor) {
        float[] own = bounds(e, screenW, screenH, ownBounds);
        int n = 0;
        for (HudElement o : elements) {
            if (o == e || o.flowsAroundOthers() || !(editor || o.visible && o.isShowing())) {
                continue;
            }
            bounds(o, screenW, screenH, other);
            if (n * 4 + 4 > obstacles.length) {
                obstacles = java.util.Arrays.copyOf(obstacles, obstacles.length * 2);
            }
            obstacles[n * 4] = (other[0] - own[0]) / e.scale;
            obstacles[n * 4 + 1] = (other[1] - own[1]) / e.scale;
            obstacles[n * 4 + 2] = other[2] / e.scale;
            obstacles[n * 4 + 3] = other[3] / e.scale;
            n++;
        }
        e.setObstacles(obstacles, n);
    }

    /** @return {x, y, scaledW, scaledH} of an element on screen */
    public static float[] bounds(HudElement e, float screenW, float screenH, float[] out) {
        float w = e.width() * e.scale;
        float h = e.height() * e.scale;
        out[0] = HudLayout.screenX(e.anchor, e.offsetX, w, screenW);
        out[1] = HudLayout.screenY(e.anchor, e.offsetY, h, screenH);
        out[2] = w;
        out[3] = h;
        return out;
    }

    /** Moves an element so its top-left is at (x, y), re-choosing the anchor. */
    public static void moveTo(HudElement e, float x, float y, float screenW, float screenH) {
        float w = e.width() * e.scale;
        float h = e.height() * e.scale;
        float[] r = HudLayout.fromScreen(x, y, w, h, screenW, screenH);
        e.anchor = HudLayout.Anchor.values()[(int) r[0]];
        e.offsetX = r[1];
        e.offsetY = r[2];
    }

    /** Changes scale, keeping the anchored corner fixed. */
    public static void setScale(HudElement e, float scale) {
        e.scale = Math.max(0.5f, Math.min(2.5f, Math.round(scale * 10) / 10f));
    }

    public static void setVisible(HudElement e, boolean visible) {
        e.visible = visible;
    }
}
