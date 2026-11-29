package wrock.ui.clickgui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PanelSlotTest {
    private static final float W = 118;
    private static final float STEP = W + 8;

    @Test
    void newPanelSkipsSavedPositions() {
        // Saved: Movement at 10, Client at 136 (the bug: Render defaulted to 136 too).
        List<float[]> taken = new ArrayList<>(List.of(new float[]{10, 34}, new float[]{136, 34}));
        float render = ClickGuiScreen.freeSlot(taken, 10, 34, STEP, W);
        assertEquals(262, render, 1e-6);
        taken.add(new float[]{render, 34});
        assertEquals(388, ClickGuiScreen.freeSlot(taken, 10, 34, STEP, W), 1e-6);
    }

    @Test
    void gapsAreReusedAndLowerPanelsDontBlock() {
        List<float[]> taken = new ArrayList<>(List.of(new float[]{10, 34}, new float[]{262, 34}, new float[]{136, 300}));
        assertEquals(136, ClickGuiScreen.freeSlot(taken, 10, 34, STEP, W), 1e-6, "the gap at 136 is free on the top row");
        // A panel dragged half-way into a slot blocks it.
        taken.add(new float[]{180, 40});
        assertEquals(388, ClickGuiScreen.freeSlot(taken, 10, 34, STEP, W), 1e-6);
    }

    @Test
    void firstRunLaysPanelsOutLeftToRight() {
        List<float[]> taken = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            float x = ClickGuiScreen.freeSlot(taken, 10, 34, STEP, W);
            assertEquals(10 + i * STEP, x, 1e-6);
            taken.add(new float[]{x, 34});
        }
    }

    @Test
    void overlapDetection() {
        List<float[]> taken = List.of(new float[]{136, 34});
        org.junit.jupiter.api.Assertions.assertTrue(ClickGuiScreen.overlaps(taken, 136, 34, W), "stacked exactly");
        org.junit.jupiter.api.Assertions.assertTrue(ClickGuiScreen.overlaps(taken, 200, 40, W), "partly on top");
        org.junit.jupiter.api.Assertions.assertFalse(ClickGuiScreen.overlaps(taken, 262, 34, W), "next slot");
        org.junit.jupiter.api.Assertions.assertFalse(ClickGuiScreen.overlaps(taken, 136, 300, W), "lower row");
    }
}
