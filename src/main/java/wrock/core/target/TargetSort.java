package wrock.core.target;

/** Target ordering. Ties always fall back to distance. */
public enum TargetSort {
    /** Nearest first. */
    DISTANCE,
    /** Lowest health first. */
    HEALTH,
    /** Smallest angle from the crosshair first. */
    ANGLE,
    /** Lowest armor first. */
    ARMOR,
    /** Not-recently-hurt first, i.e. the one that can take damage soonest. */
    HURT_TIME
}
