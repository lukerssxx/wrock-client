package wrock.config;

import com.google.gson.JsonObject;

/**
 * Something that saves to its own JSON file through {@link ConfigManager}: friends, waypoints,
 * macros. {@link ConfigManager} owns the IO, debouncing and schema checks.
 */
public interface JsonStore {
    /** @return file name inside {@code config/wrock/}, e.g. {@code friends.json} */
    String fileName();

    /** @return current schema version written to {@code schemaVersion} */
    int schemaVersion();

    /** Serializes the current state (called on the client thread). */
    JsonObject save();

    /** Replaces the current state from {@code json} (already migrated to {@link #schemaVersion()}). */
    void load(JsonObject json);

    /** Registers the callback the store calls after every change, so it gets saved. */
    void setDirtyListener(Runnable onChange);
}
