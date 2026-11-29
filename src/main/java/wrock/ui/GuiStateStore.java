package wrock.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import wrock.config.JsonStore;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code gui.json}: ClickGUI panel positions and the HUD layout. Kept out of module profiles,
 * since layout is personal to the screen, not to a play style.
 *
 * <pre>{"schemaVersion":1,
 *  "panels": {"COMBAT": {"x":10,"y":30,"collapsed":false}},
 *  "hud":    {"arraylist": {...element state...}}}</pre>
 */
public final class GuiStateStore implements JsonStore {
    /** One ClickGUI panel's saved state. */
    public record PanelState(float x, float y, boolean collapsed) {
    }

    private final Map<String, PanelState> panels = new LinkedHashMap<>();
    private final Map<String, JsonObject> hud = new LinkedHashMap<>();
    private Runnable dirty = () -> { };

    public PanelState panel(String id) { return panels.get(id); }

    public void setPanel(String id, PanelState state) {
        if (!state.equals(panels.get(id))) {
            panels.put(id, state);
            dirty.run();
        }
    }

    /** @return the saved HUD element state, or null */
    public JsonObject hudElement(String id) { return hud.get(id); }

    public void setHudElement(String id, JsonObject state) {
        if (!state.equals(hud.get(id))) {
            hud.put(id, state.deepCopy());
            dirty.run();
        }
    }

    @Override public String fileName() { return "gui.json"; }
    @Override public int schemaVersion() { return 1; }

    @Override
    public JsonObject save() {
        JsonObject root = new JsonObject();
        JsonObject p = new JsonObject();
        panels.forEach((id, s) -> {
            JsonObject o = new JsonObject();
            o.addProperty("x", s.x());
            o.addProperty("y", s.y());
            o.addProperty("collapsed", s.collapsed());
            p.add(id, o);
        });
        root.add("panels", p);
        JsonObject h = new JsonObject();
        hud.forEach((id, o) -> h.add(id, o.deepCopy()));
        root.add("hud", h);
        return root;
    }

    @Override
    public void load(JsonObject json) {
        panels.clear();
        hud.clear();
        if (json.has("panels") && json.get("panels").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("panels").entrySet()) {
                try {
                    JsonObject o = e.getValue().getAsJsonObject();
                    panels.put(e.getKey(), new PanelState(o.get("x").getAsFloat(), o.get("y").getAsFloat(),
                            o.has("collapsed") && o.get("collapsed").getAsBoolean()));
                } catch (RuntimeException ignored) {
                    // malformed entry: fall back to the default position
                }
            }
        }
        if (json.has("hud") && json.get("hud").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("hud").entrySet()) {
                if (e.getValue().isJsonObject()) {
                    hud.put(e.getKey(), e.getValue().getAsJsonObject());
                }
            }
        }
    }

    @Override public void setDirtyListener(Runnable onChange) { this.dirty = onChange; }
}
