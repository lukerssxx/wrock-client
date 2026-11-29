package wrock.core.social;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import wrock.config.JsonStore;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Friends list (case-insensitive player names). Friends are ignored by TargetManager queries
 * with {@code ignoreFriends}. Saved to {@code friends.json}.
 */
public final class FriendManager implements JsonStore {
    /** Java Edition username rules: 3-16 chars, letters, digits, underscore. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

    /** lowercase key -> name as typed. */
    private final Map<String, String> friends = new TreeMap<>();
    private Runnable dirty = () -> { };

    /** @return whether {@code name} is a valid player name */
    public static boolean isValidName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    /** @return false if the name is invalid or already a friend */
    public boolean add(String name) {
        if (!isValidName(name) || friends.containsKey(key(name))) {
            return false;
        }
        friends.put(key(name), name);
        dirty.run();
        return true;
    }

    /** @return false if they weren't a friend */
    public boolean remove(String name) {
        if (name == null || friends.remove(key(name)) == null) {
            return false;
        }
        dirty.run();
        return true;
    }

    /** @return whether {@code name} is a friend (case-insensitive) */
    public boolean isFriend(String name) {
        return name != null && friends.containsKey(key(name));
    }

    /** @return friend names in alphabetical order */
    public java.util.Collection<String> all() {
        return Collections.unmodifiableCollection(friends.values());
    }

    public void clear() {
        if (!friends.isEmpty()) {
            friends.clear();
            dirty.run();
        }
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    @Override public String fileName() { return "friends.json"; }
    @Override public int schemaVersion() { return 1; }

    @Override
    public JsonObject save() {
        JsonObject o = new JsonObject();
        JsonArray arr = new JsonArray();
        friends.values().forEach(arr::add);
        o.add("friends", arr);
        return o;
    }

    @Override
    public void load(JsonObject json) {
        friends.clear();
        if (json.has("friends") && json.get("friends").isJsonArray()) {
            for (JsonElement e : json.getAsJsonArray("friends")) {
                if (e.isJsonPrimitive() && isValidName(e.getAsString())) {
                    friends.put(key(e.getAsString()), e.getAsString());
                }
            }
        }
    }

    @Override public void setDirtyListener(Runnable onChange) { this.dirty = onChange; }
}
