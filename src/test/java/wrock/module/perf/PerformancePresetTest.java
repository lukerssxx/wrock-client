package wrock.module.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PerformancePresetTest {
    private static void atLeast(PerformancePreset hi, PerformancePreset lo) {
        assertTrue(hi.renderDistance() >= lo.renderDistance());
        assertTrue(hi.simulationDistance() >= lo.simulationDistance());
        assertTrue(hi.entityDistance() >= lo.entityDistance());
        assertTrue(hi.particles() <= lo.particles(), "fewer particles going down");
        assertTrue(hi.clouds() >= lo.clouds());
        assertTrue(hi.menuBlur() >= lo.menuBlur());
        assertTrue(hi.espCap() >= lo.espCap());
        assertTrue(!lo.entityShadows() || hi.entityShadows());
        assertTrue(!lo.guiBlur() || hi.guiBlur());
    }

    @Test
    void presetsGetCheaperInOrder() {
        atLeast(PerformancePreset.QUALITY, PerformancePreset.BALANCED);
        atLeast(PerformancePreset.BALANCED, PerformancePreset.MAX_FPS);
    }

    @Test
    void valuesAreInsideVanillaRanges() {
        for (PerformancePreset p : new PerformancePreset[]{PerformancePreset.QUALITY, PerformancePreset.BALANCED, PerformancePreset.MAX_FPS}) {
            assertTrue(p.renderDistance() >= 2 && p.renderDistance() <= 32);
            assertTrue(p.simulationDistance() >= 5 && p.simulationDistance() <= 32);
            assertTrue(p.entityDistance() >= 0.5 && p.entityDistance() <= 5.0);
            assertTrue(p.particles() >= 0 && p.particles() <= 2);
            assertTrue(p.clouds() >= 0 && p.clouds() <= 2);
            assertTrue(p.menuBlur() >= 0 && p.menuBlur() <= 10);
        }
    }
}
