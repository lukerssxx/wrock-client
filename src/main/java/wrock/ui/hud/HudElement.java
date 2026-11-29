package wrock.ui.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import wrock.setting.Setting;
import wrock.ui.Theme;
import wrock.render.FontRenderer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * One HUD widget. Position is an {@link HudLayout.Anchor} plus an offset, with a scale and a
 * visibility flag, all edited in the HUD editor and saved to {@code gui.json} with the element's
 * own settings.
 *
 * <p>Subclasses draw in local coordinates (0,0 = top-left, unscaled). {@link HudManager} applies
 * position and scale. {@link #width()}/{@link #height()} must report the size of what was (or
 * will be) drawn; the editor uses them for hit boxes and snapping.</p>
 */
public abstract class HudElement {
    private final String id;
    private final String name;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final HudLayout.Anchor defaultAnchor;
    private final float defaultX;
    private final float defaultY;
    private final boolean defaultVisible;

    HudLayout.Anchor anchor;
    float offsetX;
    float offsetY;
    float scale = 1f;
    boolean visible;

    protected HudElement(String id, String name, HudLayout.Anchor anchor, float x, float y, boolean visible) {
        this.id = id;
        this.name = name;
        this.defaultAnchor = anchor;
        this.defaultX = x;
        this.defaultY = y;
        this.defaultVisible = visible;
        resetLayout();
    }

    public final String id() { return id; }
    public final String name() { return name; }
    public final boolean isVisible() { return visible; }
    public final HudLayout.Anchor anchor() { return anchor; }
    public final float scale() { return scale; }
    public final List<Setting<?>> settings() { return Collections.unmodifiableList(settings); }

    protected final <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    /** Restores default position, scale and visibility. */
    public final void resetLayout() {
        anchor = defaultAnchor;
        offsetX = defaultX;
        offsetY = defaultY;
        scale = 1f;
        visible = defaultVisible;
    }

    /** @return unscaled width of the current content */
    public abstract float width();

    /** @return unscaled height of the current content */
    public abstract float height();

    /**
     * Draws the element in local coordinates.
     *
     * @param editor true in the HUD editor: draw sample content if there's nothing live to show
     */
    public abstract void render(GuiGraphics g, float partialTick, boolean editor);

    /**
     * Optional screen-space drawing outside the element's box (e.g. damage numbers floating over
     * entities). Called after all elements render, for visible elements, in game only.
     */
    /**
     * @return whether the element draws anything in game right now (e.g. the potion list with no
     *         effects doesn't). Elements that aren't showing don't push others around.
     */
    public boolean isShowing() {
        return true;
    }

    /** @return whether this element lays itself out around other visible elements (see {@link #setObstacles}) */
    public boolean flowsAroundOthers() {
        return false;
    }

    /**
     * Called before {@link #render} for elements that {@link #flowsAroundOthers()}: the other
     * visible elements' bounds in this element's local coordinates ({@code x, y, w, h}
     * quadruples). The array is reused; don't keep it.
     */
    public void setObstacles(float[] localRects, int count) {
    }

    public void renderOverlay(GuiGraphics g) {
    }

    /** Called once per client tick in a world (for elements that sample game state). */
    public void tick() {
    }

    /** @return whether content is right-aligned (anchored to the right third) */
    protected final boolean alignRight() {
        return anchor.fx == 1f;
    }

    protected static Theme theme() { return Theme.INSTANCE; }

    protected static FontRenderer font() { return Theme.INSTANCE.font(); }

    // ---- persistence ----

    final JsonObject save() {
        JsonObject o = new JsonObject();
        o.addProperty("anchor", anchor.name());
        o.addProperty("x", offsetX);
        o.addProperty("y", offsetY);
        o.addProperty("scale", scale);
        o.addProperty("visible", visible);
        JsonObject s = new JsonObject();
        for (Setting<?> st : settings) {
            s.add(st.name(), st.toJson());
        }
        o.add("settings", s);
        return o;
    }

    final void load(JsonObject o) {
        try {
            anchor = HudLayout.Anchor.valueOf(o.get("anchor").getAsString());
            offsetX = o.get("x").getAsFloat();
            offsetY = o.get("y").getAsFloat();
            scale = Math.max(0.5f, Math.min(2.5f, o.get("scale").getAsFloat()));
            visible = o.get("visible").getAsBoolean();
        } catch (RuntimeException e) {
            resetLayout();
        }
        if (o.has("settings") && o.get("settings").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("settings").entrySet()) {
                for (Setting<?> st : settings) {
                    if (st.name().equalsIgnoreCase(e.getKey())) {
                        st.fromJson(e.getValue());
                    }
                }
            }
        }
    }
}
