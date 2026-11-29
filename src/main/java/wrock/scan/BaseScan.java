package wrock.scan;

import java.util.function.Function;

/**
 * BaseFinder's chunk score: weighted counts of blocks players place, with diminishing returns,
 * a bonus for variety, and a penalty for markers of natural structures.
 *
 * <p>Heuristic, documented honestly: the client can't see structure bounding boxes, so
 * planks/bricks from villages, mineshafts or shipwrecks can't be excluded directly. Instead:
 * <ul>
 *   <li>Building blocks weigh little and are capped, so a mineshaft's planks alone don't score.</li>
 *   <li>A chunk with natural-structure markers (cobweb + rail: mineshaft; bell: village;
 *   spawner: dungeon/stronghold) has its score multiplied by {@link #NATURAL_PENALTY}.</li>
 *   <li>Three or more indicator kinds together (e.g. chests + beds + concrete) get a
 *   {@link #VARIETY_BONUS} multiplier: that mix is rare in natural generation.</li>
 * </ul>
 */
public final class BaseScan {
    public static final double NATURAL_PENALTY = 0.3;
    public static final double VARIETY_BONUS = 1.5;

    /** Indicator kinds with weight per block and a cap on how many count. */
    public enum Indicator {
        STORAGE(10, 30),
        BED(8, 10),
        WORKSTATION(6, 15),
        CONCRETE(1.0, 200),
        GLASS(0.5, 200),
        DOOR(2, 20),
        BUILDING(0.25, 300),
        LIGHT(0.8, 40),
        // Natural-structure markers (weight 0; only used for the penalty).
        MARKER_RAIL(0, 0),
        MARKER_COBWEB(0, 0),
        MARKER_BELL(0, 0),
        MARKER_SPAWNER(0, 0);

        public final double weight;
        public final int cap;

        Indicator(double weight, int cap) {
            this.weight = weight;
            this.cap = cap;
        }

        public boolean isMarker() { return weight == 0; }
    }

    /** @param counts blocks found per {@link Indicator} ordinal */
    /**
     * @param centerY weight-averaged world Y of the scoring blocks: the height the base is at
     *                (where BaseFinder draws its marker)
     */
    public record Result(double score, int[] counts, int centerY) {
        public int count(Indicator i) { return counts[i.ordinal()]; }
    }

    private BaseScan() {
    }

    /**
     * @param classify maps a state to its indicator, or null if it's not one (must be thread-safe)
     * @return the result, or null if the chunk has no indicators at all
     */
    public static <S> Result scan(BlockSource<S> src, Function<S, Indicator> classify) {
        int[] counts = new int[Indicator.values().length];
        boolean any = false;
        double sumY = 0;
        double sumW = 0;
        for (int s = 0; s < src.sectionCount(); s++) {
            if (!src.hasSection(s) || !src.sectionMaybeHas(s, st -> classify.apply(st) != null)) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        Indicator ind = classify.apply(src.get(s, x, y, z));
                        if (ind != null) {
                            counts[ind.ordinal()]++;
                            any = true;
                            sumY += ind.weight * (src.minY() + s * 16 + y);
                            sumW += ind.weight;
                        }
                    }
                }
            }
        }
        if (!any) {
            return null;
        }
        int centerY = sumW > 0 ? (int) Math.floor(sumY / sumW) : src.minY();
        return new Result(score(counts), counts, centerY);
    }

    /** The scoring formula (separate for tests). */
    public static double score(int[] counts) {
        double score = 0;
        int kinds = 0;
        for (Indicator i : Indicator.values()) {
            int c = counts[i.ordinal()];
            if (i.isMarker() || c == 0) {
                continue;
            }
            kinds++;
            // Linear up to the cap, then logarithmic: a vault of 300 chests still beats 30.
            double effective = c <= i.cap ? c : i.cap + Math.log1p(c - i.cap) * 2;
            score += i.weight * effective;
        }
        if (kinds >= 3) {
            score *= VARIETY_BONUS;
        }
        boolean mineshaft = counts[Indicator.MARKER_RAIL.ordinal()] > 0 && counts[Indicator.MARKER_COBWEB.ordinal()] > 0;
        boolean natural = mineshaft || counts[Indicator.MARKER_BELL.ordinal()] > 0
                || counts[Indicator.MARKER_SPAWNER.ordinal()] > 0;
        if (natural) {
            score *= NATURAL_PENALTY;
        }
        return Math.round(score * 10) / 10.0;
    }
}
