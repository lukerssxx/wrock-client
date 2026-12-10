package wrock.module.movement;

/**
 * Pure movement math shared by the movement modules. No Minecraft types, so it's unit-tested.
 */
public final class MoveMath {
    private MoveMath() {
    }

    /**
     * Turns a strafe/forward input (each -1..1, as in {@code ClientInput.getMoveVector()}) and a
     * yaw in degrees into a world-space horizontal direction, scaled to {@code speed}. Matches how
     * vanilla rotates input ({@code Entity.getInputVector}): yaw 0 faces +Z, 90 faces -X.
     * Diagonal input is normalized so it isn't faster than straight input.
     *
     * @return {x, z}; {0, 0} when there's no input
     */
    public static double[] direction(double strafe, double forward, float yawDegrees, double speed) {
        double len = Math.sqrt(strafe * strafe + forward * forward);
        if (len < 1.0E-4) {
            return new double[]{0, 0};
        }
        if (len > 1) {
            strafe /= len;
            forward /= len;
        }
        double rad = Math.toRadians(yawDegrees);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);
        return new double[]{(strafe * cos - forward * sin) * speed, (forward * cos + strafe * sin) * speed};
    }

    /** Vertical flight speed from the jump and sneak keys: up, down, or hover (0). */
    public static double vertical(boolean up, boolean down, double speed) {
        return up == down ? 0 : up ? speed : -speed;
    }

    /**
     * Whether NoFall should mark a movement packet as on-ground. The server takes fall damage
     * from the distance fallen since the last on-ground packet ({@code ceil(distance - 3)}), so
     * resetting it once the fall passes {@code threshold} keeps it under the damage line.
     */
    public static boolean noFallShouldFlag(double fallDistance, double verticalSpeed, boolean fallFlying, double threshold) {
        return !fallFlying && verticalSpeed < 0 && fallDistance >= threshold;
    }
}
