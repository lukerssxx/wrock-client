package wrock.command;

import java.util.Collection;

/** Game state the commands need, behind an interface so commands are unit-testable. */
public interface Environment {
    /** @return the waypoint world key for the current world, or null when not in one */
    String worldKey();

    /** @return the current dimension id, e.g. {@code minecraft:overworld} */
    String dimension();

    /** @return the player's block position {@code {x, y, z}}, or null */
    int[] blockPos();

    /** @return names of players on the tab list (for suggestions) */
    Collection<String> onlinePlayers();

    /** @return the current server's address, or null in singleplayer */
    String serverAddress();

    /** Closes any open Wrock screen (part of {@code .panic}). */
    void closeScreens();
}
