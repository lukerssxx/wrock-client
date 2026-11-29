package wrock.ui.hud;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import wrock.ui.GuiStateStore;

import static org.junit.jupiter.api.Assertions.*;

class HudLayoutTest {
    static final float W = 640, H = 360;

    @Test
    void anchorsGrowAwayFromTheirEdge() {
        // Top-right, 2px margin, 50 wide -> left edge at 640 - 2 - 50.
        assertEquals(588, HudLayout.screenX(HudLayout.Anchor.TOP_RIGHT, -2, 50, W), 1e-4);
        assertEquals(4, HudLayout.screenX(HudLayout.Anchor.TOP_LEFT, 4, 50, W), 1e-4);
        assertEquals(295, HudLayout.screenX(HudLayout.Anchor.TOP_CENTER, 0, 50, W), 1e-4);
        assertEquals(360 - 30 - 20, HudLayout.screenY(HudLayout.Anchor.BOTTOM_LEFT, -30, 20, H), 1e-4);
    }

    @Test
    void fromScreenIsInverseAndPicksThird() {
        float[][] cases = {{5, 5, 40, 10}, {600, 5, 30, 10}, {300, 170, 40, 20}, {10, 330, 40, 20}, {590, 330, 40, 20}};
        HudLayout.Anchor[] expected = {HudLayout.Anchor.TOP_LEFT, HudLayout.Anchor.TOP_RIGHT, HudLayout.Anchor.CENTER,
                HudLayout.Anchor.BOTTOM_LEFT, HudLayout.Anchor.BOTTOM_RIGHT};
        for (int i = 0; i < cases.length; i++) {
            float[] c = cases[i];
            float[] r = HudLayout.fromScreen(c[0], c[1], c[2], c[3], W, H);
            HudLayout.Anchor a = HudLayout.Anchor.values()[(int) r[0]];
            assertEquals(expected[i], a);
            assertEquals(c[0], HudLayout.screenX(a, r[1], c[2], W), 1e-3);
            assertEquals(c[1], HudLayout.screenY(a, r[2], c[3], H), 1e-3);
        }
    }

    @Test
    void positionSurvivesResizeRelativeToAnchor() {
        float[] r = HudLayout.fromScreen(600, 5, 30, 10, W, H); // top-right
        HudLayout.Anchor a = HudLayout.Anchor.values()[(int) r[0]];
        // Window grows: element keeps its distance from the right edge.
        float before = W - (HudLayout.screenX(a, r[1], 30, W) + 30);
        float after = 1000 - (HudLayout.screenX(a, r[1], 30, 1000) + 30);
        assertEquals(before, after, 1e-3);
    }

    @Test
    void snapToEdgesAndCenter() {
        float[] s = HudLayout.snap(4.5f, 100, 40, 20, W, H);
        assertEquals(HudLayout.MARGIN, s[0], 1e-4);
        assertEquals(1, s[2]);
        s = HudLayout.snap(298, 168, 40, 20, W, H);
        assertEquals(300, s[0], 1e-4);
        assertEquals(170, s[1], 1e-4);
        s = HudLayout.snap(200, 100, 40, 20, W, H);
        assertEquals(200, s[0], 1e-4);
        assertEquals(0, s[2]);
        float[] c = HudLayout.clamp(-10, 400, 40, 20, W, H);
        assertEquals(0, c[0]);
        assertEquals(340, c[1]);
    }

    @Test
    void guiStoreRoundTrip() {
        GuiStateStore a = new GuiStateStore();
        int[] dirty = {0};
        a.setDirtyListener(() -> dirty[0]++);
        a.setPanel("COMBAT", new GuiStateStore.PanelState(10, 30, true));
        a.setPanel("COMBAT", new GuiStateStore.PanelState(10, 30, true)); // unchanged: no dirty
        var hud = JsonParser.parseString("{\"anchor\":\"TOP_RIGHT\",\"x\":-2,\"y\":2,\"scale\":1.5,\"visible\":true}").getAsJsonObject();
        a.setHudElement("arraylist", hud);
        assertEquals(2, dirty[0]);
        GuiStateStore b = new GuiStateStore();
        b.load(JsonParser.parseString(a.save().toString()).getAsJsonObject());
        assertEquals(new GuiStateStore.PanelState(10, 30, true), b.panel("COMBAT"));
        assertEquals(hud, b.hudElement("arraylist"));
        b.load(JsonParser.parseString("{\"panels\":{\"X\":{\"x\":\"bad\"}}}").getAsJsonObject());
        assertNull(b.panel("X"), "malformed entries fall back to defaults");
    }

    @org.junit.jupiter.api.Test
    void rowsFlowBelowObstacles() {
        // A 60x60 box at local (40, 20); rows are 11 high.
        float[] box = {40, 20, 60, 60};
        org.junit.jupiter.api.Assertions.assertEquals(0, wrock.ui.hud.HudLayout.flow(0, 11, 50, 90, box, 1, 1), 1e-6, "above it: stays");
        org.junit.jupiter.api.Assertions.assertEquals(81, wrock.ui.hud.HudLayout.flow(15, 11, 50, 90, box, 1, 1), 1e-6, "overlapping: just below");
        org.junit.jupiter.api.Assertions.assertEquals(15, wrock.ui.hud.HudLayout.flow(15, 11, 0, 30, box, 1, 1), 1e-6, "beside it: stays");
        // Stacked obstacles: moves past both.
        float[] two = {40, 20, 60, 60, 40, 81, 60, 30};
        org.junit.jupiter.api.Assertions.assertEquals(112, wrock.ui.hud.HudLayout.flow(15, 11, 50, 90, two, 2, 1), 1e-6);
    }
}
