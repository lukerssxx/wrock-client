package wrock.module.player;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerLogicTest {
    private static final boolean[] ALL = {true, true, true, true, true, true, true, true, true};

    @Test
    void autoToolPicksFastestToolThatDrops() {
        // Slot 0 fist (1), 1 pickaxe (8, drops), 2 shovel (1), 3 golden pickaxe (12, drops).
        float[] speed = {1, 8, 1, 12, 1, 1, 1, 1, 1};
        boolean[] drops = {false, true, false, true, false, false, false, false, false};
        assertEquals(3, AutoTool.bestSlot(speed, drops, ALL, 0));
    }

    @Test
    void autoToolPrefersDropsOverRawSpeed() {
        // A fast tool that drops nothing loses to a slower one that drops the block.
        float[] speed = {1, 15, 4, 1, 1, 1, 1, 1, 1};
        boolean[] drops = {false, false, true, false, false, false, false, false, false};
        assertEquals(2, AutoTool.bestSlot(speed, drops, ALL, 0));
    }

    @Test
    void autoToolKeepsCurrentSlotOnTiesAndSkipsWornTools() {
        float[] speed = {1, 1, 1, 1, 1, 1, 1, 1, 1};
        boolean[] drops = {true, true, true, true, true, true, true, true, true};
        assertEquals(4, AutoTool.bestSlot(speed, drops, ALL, 4), "no change for a tie");
        float[] speed2 = {1, 9, 1, 1, 1, 1, 1, 1, 1};
        boolean[] usable = {true, false, true, true, true, true, true, true, true};
        assertEquals(0, AutoTool.bestSlot(speed2, drops, usable, 0), "the nearly broken tool is skipped");
    }

    @Test
    void autoEatScoring() {
        // Golden carrot (6, 14.4) vs steak (8, 12.8).
        assertTrue(AutoEat.score(6, 14.4f, AutoEat.Prefer.SATURATION) > AutoEat.score(8, 12.8f, AutoEat.Prefer.SATURATION));
        assertTrue(AutoEat.score(8, 12.8f, AutoEat.Prefer.HUNGER) > AutoEat.score(6, 14.4f, AutoEat.Prefer.HUNGER));
    }

    @Test
    void replenishRules() {
        assertTrue(AutoReplenish.needsRefill(0, true, 64, 8), "emptied slot");
        assertTrue(AutoReplenish.needsRefill(8, false, 64, 8), "at the threshold");
        assertFalse(AutoReplenish.needsRefill(9, false, 64, 8));
        assertFalse(AutoReplenish.needsRefill(16, false, 16, 32), "a full stack of 16 needs nothing");
    }
}
