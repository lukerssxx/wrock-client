package wrock.core.social;

/**
 * A saved location.
 *
 * @param name      unique within its world
 * @param world     world key: {@code sp:<save folder>} or {@code mp:<host:port>}
 * @param dimension dimension id, e.g. {@code minecraft:overworld}
 * @param color     ARGB
 */
public record Waypoint(String name, String world, String dimension, int x, int y, int z, int color, boolean visible) {
}
