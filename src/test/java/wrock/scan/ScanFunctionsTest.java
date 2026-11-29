package wrock.scan;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScanFunctionsTest {
    @Test
    void posPacksLikeBlockPos() {
        int[][] cases = {{0, 0, 0}, {-1, -64, -1}, {29999999, 319, -29999999}, {123, -2048, 456}, {-33554432, 2047, 33554431}};
        for (int[] c : cases) {
            long p = Pos.pack(c[0], c[1], c[2]);
            assertEquals(c[0], Pos.x(p));
            assertEquals(c[1], Pos.y(p));
            assertEquals(c[2], Pos.z(p));
        }
    }

    @Test
    void lightScanSkipsSectionsWithoutLightsAndBuckets() {
        ArraySource src = new ArraySource(1, -2, -64, 24);
        src.set(0, -64, 0, "stone"); // section 0 present, no lights
        // Six torches in one 8x8x8 bucket (local 0-7, y 64-71), one lava far away.
        for (int i = 0; i < 6; i++) {
            src.set(i, 64 + i, 1, "torch");
        }
        src.set(15, 200, 15, "lava");
        LightScan.Result r = LightScan.scan(src, s -> s.equals("torch") || s.equals("lava"), s -> s.equals("torch") ? 0 : 3);
        assertNotNull(r);
        assertEquals(7, r.positions().length);
        assertEquals(16, Pos.x(r.positions()[0]), "world coords: chunk 1 -> x 16");
        assertEquals(-32 + 1, Pos.z(r.positions()[0]));
        int max = 0, maxIdx = -1;
        for (int i = 0; i < r.buckets().length; i++) {
            if (r.buckets()[i] > max) {
                max = r.buckets()[i];
                maxIdx = i;
            }
        }
        assertEquals(6, max);
        assertEquals(64, r.bucketY(maxIdx));
        assertEquals(16, r.bucketX(maxIdx));
        assertEquals(-32, r.bucketZ(maxIdx));
        // Section 0 was skipped by the palette check: reads only from the two lit sections.
        assertEquals(2 * 4096, src.reads);
        assertNull(LightScan.scan(new ArraySource(0, 0, -64, 24).set(0, 0, 0, "stone"), "torch"::equals, s -> 0));
    }

    @Test
    void blockMatchCapsPerChunk() {
        ArraySource src = new ArraySource(0, 0, 0, 16);
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    src.set(x, y, z, "ore");
                }
            }
        }
        for (int y = 16; y < 32; y++) {
            src.set(0, y, 0, "ore");
        }
        long[] r = BlockMatchScan.scan(src, "ore"::equals);
        assertEquals(BlockMatchScan.MAX_PER_CHUNK, r.length);
    }

    @Test
    void baseScoring() {
        int[] c = new int[BaseScan.Indicator.values().length];
        c[BaseScan.Indicator.STORAGE.ordinal()] = 4;
        assertEquals(40.0, BaseScan.score(c));
        c[BaseScan.Indicator.BED.ordinal()] = 1;
        c[BaseScan.Indicator.CONCRETE.ordinal()] = 20;
        // 40 + 8 + 20 = 68, three kinds -> x1.5
        assertEquals(102.0, BaseScan.score(c));
        c[BaseScan.Indicator.MARKER_BELL.ordinal()] = 1;
        assertEquals(30.6, BaseScan.score(c), 1e-9, "village marker penalty");

        int[] mine = new int[c.length];
        mine[BaseScan.Indicator.BUILDING.ordinal()] = 120;
        mine[BaseScan.Indicator.MARKER_RAIL.ordinal()] = 10;
        mine[BaseScan.Indicator.MARKER_COBWEB.ordinal()] = 3;
        assertTrue(BaseScan.score(mine) < 10, "a mineshaft's planks don't look like a base");

        int[] vault = new int[c.length];
        vault[BaseScan.Indicator.STORAGE.ordinal()] = 300;
        int[] smaller = new int[c.length];
        smaller[BaseScan.Indicator.STORAGE.ordinal()] = 30;
        assertTrue(BaseScan.score(vault) > BaseScan.score(smaller), "diminishing, but still increasing");
        assertTrue(BaseScan.score(vault) < 10 * BaseScan.score(smaller));
    }

    @Test
    void baseScanCountsIndicators() {
        ArraySource src = new ArraySource(0, 0, 0, 4).set(1, 10, 1, "chest").set(2, 10, 1, "chest").set(3, 11, 1, "bed");
        BaseScan.Result r = BaseScan.scan(src, s -> switch (s) {
            case "chest" -> BaseScan.Indicator.STORAGE;
            case "bed" -> BaseScan.Indicator.BED;
            default -> null;
        });
        assertEquals(2, r.count(BaseScan.Indicator.STORAGE));
        assertEquals(1, r.count(BaseScan.Indicator.BED));
        assertEquals(28.0, r.score());
        // (10*10 + 10*10 + 8*11) / 28 = 10.29 -> the base sits at y 10, wherever the player is.
        assertEquals(10, r.centerY());
    }

    @Test
    void baseScanCenterYUsesWorldCoordinatesBelowZero() {
        ArraySource src = new ArraySource(0, 0, -64, 8).set(4, -50, 4, "chest");
        BaseScan.Result r = BaseScan.scan(src, s -> "chest".equals(s) ? BaseScan.Indicator.STORAGE : null);
        assertEquals(-50, r.centerY());
    }

    @Test
    void blockMatchResultsAreInAscendingY() {
        ArraySource src = new ArraySource(0, 0, -64, 10)
                .set(3, 70, 3, "ore").set(1, -60, 9, "ore").set(15, 5, 0, "ore").set(0, -60, 0, "ore");
        long[] r = BlockMatchScan.scan(src, "ore"::equals);
        for (int i = 1; i < r.length; i++) {
            assertTrue(Pos.y(r[i]) >= Pos.y(r[i - 1]), "Y order");
        }
        assertEquals(-60, Pos.y(r[0]));
        assertEquals(70, Pos.y(r[r.length - 1]));
    }
}
