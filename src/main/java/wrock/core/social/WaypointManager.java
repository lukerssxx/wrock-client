package wrock.core.social;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import wrock.config.JsonStore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Waypoints, grouped by world (singleplayer save or server address) and dimension. Saved to
 * {@code waypoints.json}. Rendering (WaypointESP) comes in Stage 4; BaseFinder adds waypoints
 * through {@link #add}.
 */
public final class WaypointManager implements JsonStore {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_\\-]{1,32}");
    /** Default color cycle for new waypoints. */
    private static final int[] PALETTE = {0xFF8B5CF6, 0xFF22D3EE, 0xFF34D399, 0xFFFBBF24, 0xFFF87171, 0xFFF472B6};

    private final List<Waypoint> waypoints = new ArrayList<>();
    private Runnable dirty = () -> { };

    /** @return whether {@code name} is valid: 1-32 of letters, digits, {@code _} or {@code -} */
    public static boolean isValidName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    /**
     * Adds a waypoint, picking a palette color.
     *
     * @return the new waypoint, or null if the name is invalid or taken in that world
     */
    public Waypoint add(String name, String world, String dimension, int x, int y, int z) {
        if (!isValidName(name) || get(world, name) != null) {
            return null;
        }
        int color = PALETTE[forWorld(world).size() % PALETTE.length];
        Waypoint w = new Waypoint(name, world, dimension, x, y, z, color, true);
        waypoints.add(w);
        dirty.run();
        return w;
    }

    /** @return whether a waypoint was removed */
    public boolean remove(String world, String name) {
        boolean removed = waypoints.removeIf(w -> w.world().equals(world) && w.name().equalsIgnoreCase(name));
        if (removed) {
            dirty.run();
        }
        return removed;
    }

    /** @return the waypoint called {@code name} in {@code world}, or null */
    public Waypoint get(String world, String name) {
        for (Waypoint w : waypoints) {
            if (w.world().equals(world) && w.name().equalsIgnoreCase(name)) {
                return w;
            }
        }
        return null;
    }

    /** @return waypoints in {@code world}, in creation order */
    public List<Waypoint> forWorld(String world) {
        List<Waypoint> out = new ArrayList<>();
        for (Waypoint w : waypoints) {
            if (w.world().equals(world)) {
                out.add(w);
            }
        }
        return out;
    }

    /** @return every waypoint */
    public List<Waypoint> all() { return Collections.unmodifiableList(waypoints); }

    /** @return a world key: {@code sp:<folder>} for singleplayer, {@code mp:<host:port>} otherwise */
    public static String worldKey(boolean singleplayer, String id) {
        return (singleplayer ? "sp:" : "mp:") + id.toLowerCase(Locale.ROOT);
    }

    @Override public String fileName() { return "waypoints.json"; }
    @Override public int schemaVersion() { return 1; }

    @Override
    public JsonObject save() {
        JsonObject o = new JsonObject();
        JsonArray arr = new JsonArray();
        for (Waypoint w : waypoints) {
            JsonObject j = new JsonObject();
            j.addProperty("name", w.name());
            j.addProperty("world", w.world());
            j.addProperty("dimension", w.dimension());
            j.addProperty("x", w.x());
            j.addProperty("y", w.y());
            j.addProperty("z", w.z());
            j.addProperty("color", String.format(Locale.ROOT, "#%08X", w.color()));
            j.addProperty("visible", w.visible());
            arr.add(j);
        }
        o.add("waypoints", arr);
        return o;
    }

    @Override
    public void load(JsonObject json) {
        waypoints.clear();
        if (!json.has("waypoints") || !json.get("waypoints").isJsonArray()) {
            return;
        }
        for (JsonElement e : json.getAsJsonArray("waypoints")) {
            try {
                JsonObject j = e.getAsJsonObject();
                String name = j.get("name").getAsString();
                String world = j.get("world").getAsString();
                if (!isValidName(name) || get(world, name) != null) {
                    continue;
                }
                Integer color = wrock.setting.ColorSetting.parseHex(j.has("color") ? j.get("color").getAsString() : "#FF8B5CF6");
                waypoints.add(new Waypoint(name, world,
                        j.has("dimension") ? j.get("dimension").getAsString() : "minecraft:overworld",
                        j.get("x").getAsInt(), j.get("y").getAsInt(), j.get("z").getAsInt(),
                        color == null ? 0xFF8B5CF6 : color,
                        !j.has("visible") || j.get("visible").getAsBoolean()));
            } catch (RuntimeException ignored) {
                // Skip malformed entries; keep the rest.
            }
        }
    }

    @Override public void setDirtyListener(Runnable onChange) { this.dirty = onChange; }
}
