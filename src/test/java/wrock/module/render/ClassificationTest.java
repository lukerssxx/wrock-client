package wrock.module.render;

import org.junit.jupiter.api.Test;
import wrock.scan.BaseScan;

import static org.junit.jupiter.api.Assertions.*;

class ClassificationTest {
    @Test
    void lightCategories() {
        assertEquals(LightEsp.TORCH, LightEsp.category("minecraft:wall_torch"));
        assertEquals(LightEsp.TORCH, LightEsp.category("minecraft:soul_torch"));
        assertEquals(LightEsp.LANTERN, LightEsp.category("minecraft:soul_lantern"));
        assertEquals(LightEsp.GLOW, LightEsp.category("minecraft:sea_lantern"), "sea lantern is a glow block, not a lantern");
        assertEquals(LightEsp.GLOW, LightEsp.category("minecraft:glowstone"));
        assertEquals(LightEsp.FIRE, LightEsp.category("minecraft:lava"));
        assertEquals(LightEsp.FIRE, LightEsp.category("minecraft:soul_campfire"));
        assertEquals(LightEsp.OTHER, LightEsp.category("minecraft:amethyst_cluster"));
    }

    @Test
    void baseIndicators() {
        assertEquals(BaseScan.Indicator.STORAGE, BaseFinder.classify("chest"));
        assertEquals(BaseScan.Indicator.STORAGE, BaseFinder.classify("lime_shulker_box"));
        assertEquals(BaseScan.Indicator.BED, BaseFinder.classify("red_bed"));
        assertEquals(BaseScan.Indicator.WORKSTATION, BaseFinder.classify("blast_furnace"));
        assertEquals(BaseScan.Indicator.CONCRETE, BaseFinder.classify("white_concrete"));
        assertNull(BaseFinder.classify("white_concrete_powder"), "powder isn't concrete");
        assertEquals(BaseScan.Indicator.GLASS, BaseFinder.classify("tinted_glass"));
        assertEquals(BaseScan.Indicator.DOOR, BaseFinder.classify("spruce_trapdoor"));
        assertEquals(BaseScan.Indicator.BUILDING, BaseFinder.classify("oak_planks"));
        assertEquals(BaseScan.Indicator.MARKER_COBWEB, BaseFinder.classify("cobweb"));
        assertNull(BaseFinder.classify("stone"));
        assertNull(BaseFinder.classify("nether_bricks"), "fortresses are natural");
    }

    @Test
    void chunkTrailPacksTickAndHeight() {
        for (int y : new int[]{-64, -1, 0, 63, 319, 2047, -2048}) {
            long v = ChunkTrail.pack(123_456_789L, y);
            assertEquals(123_456_789L, ChunkTrail.visitTick(v));
            assertEquals(y, ChunkTrail.visitY(v));
        }
    }

    @Test
    void breadcrumbsBreakAboveAnyRealStep() {
        // Elytra tops out near 3-4 blocks/tick and terminal fall speed is ~3.9; a /tp or pearl is far beyond.
        assertTrue(Breadcrumbs.MAX_STEP > 4 && Breadcrumbs.MAX_STEP < 16);
    }

    @Test
    void blockMatchSkipsChunksOutOfVerticalRange() {
        long[] bedrockFloor = {wrock.scan.Pos.pack(0, -64, 0), wrock.scan.Pos.pack(5, -60, 5)};
        assertTrue(BlockMatchRenderer.outsideY(bedrockFloor, 65, 64), "130 blocks above the floor");
        assertFalse(BlockMatchRenderer.outsideY(bedrockFloor, -30, 32));
        long[] tall = {wrock.scan.Pos.pack(0, -64, 0), wrock.scan.Pos.pack(0, 200, 0)};
        assertFalse(BlockMatchRenderer.outsideY(tall, 65, 8), "matches span the player's height");
    }

    @Test
    void breakProgressFraction() {
        assertEquals(0.1f, BreakIndicators.fraction(0), 1e-6);
        assertEquals(1.0f, BreakIndicators.fraction(9), 1e-6);
        assertEquals(1.0f, BreakIndicators.fraction(12), 1e-6, "clamped");
        assertEquals(0.0f, BreakIndicators.fraction(-1), 1e-6);
    }
}
