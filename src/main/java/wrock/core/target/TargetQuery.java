package wrock.core.target;

/**
 * What a module wants from {@link TargetManager}. Immutable; build one per settings change,
 * not per tick.
 *
 * @param range         max distance from the eyes to the nearest point of the hitbox
 * @param fov           full cone angle in degrees (360 = everywhere)
 * @param players       include other players
 * @param hostiles      include hostile mobs
 * @param passives      include animals and other passive mobs
 * @param invisibles    include invisible entities
 * @param throughWalls  skip the line-of-sight check
 * @param ignoreFriends drop players on the friends list
 * @param sort          ordering of the result
 * @param maxTargets    result size cap (&ge; 1)
 */
public record TargetQuery(double range, double fov, boolean players, boolean hostiles, boolean passives,
                          boolean invisibles, boolean throughWalls, boolean ignoreFriends,
                          TargetSort sort, int maxTargets) {
    public TargetQuery {
        if (range < 0 || fov <= 0 || maxTargets < 1) {
            throw new IllegalArgumentException("range >= 0, fov > 0, maxTargets >= 1");
        }
    }
}
