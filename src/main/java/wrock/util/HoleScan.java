package wrock.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds "safe holes" (crystal-PvP): a 1x1 air column two blocks tall whose floor and four sides
 * are blast-resistant. All-bedrock holes are {@link Type#BEDROCK}, anything mixing in obsidian
 * (or other resistant blocks) is {@link Type#SAFE}. Pure, with a lookup interface for tests.
 */
public final class HoleScan {
    public static final int AIR = 0;
    public static final int BEDROCK = 1;
    public static final int RESISTANT = 2;
    public static final int OTHER = 3;

    public enum Type { BEDROCK, SAFE }

    /** One found hole (the air block the player stands in). */
    public record Hole(int x, int y, int z, Type type) {
    }

    @FunctionalInterface
    public interface Lookup {
        /** @return {@link #AIR}, {@link #BEDROCK}, {@link #RESISTANT} or {@link #OTHER} */
        int kind(int x, int y, int z);
    }

    private HoleScan() {
    }

    /** @return the hole type at (x, y, z), or null if it isn't one */
    public static Type check(Lookup l, int x, int y, int z) {
        if (l.kind(x, y, z) != AIR || l.kind(x, y + 1, z) != AIR) {
            return null;
        }
        int[][] around = {{0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
        boolean allBedrock = true;
        for (int[] d : around) {
            int k = l.kind(x + d[0], y + d[1], z + d[2]);
            if (k != BEDROCK && k != RESISTANT) {
                return null;
            }
            allBedrock &= k == BEDROCK;
        }
        return allBedrock ? Type.BEDROCK : Type.SAFE;
    }

    /** Scans a box around (cx, cy, cz). */
    public static List<Hole> scan(Lookup l, int cx, int cy, int cz, int radius, int vertical) {
        List<Hole> out = new ArrayList<>();
        for (int y = cy - vertical; y <= cy + vertical; y++) {
            for (int x = cx - radius; x <= cx + radius; x++) {
                for (int z = cz - radius; z <= cz + radius; z++) {
                    Type t = check(l, x, y, z);
                    if (t != null) {
                        out.add(new Hole(x, y, z, t));
                    }
                }
            }
        }
        return out;
    }
}
