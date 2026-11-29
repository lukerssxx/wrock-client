package wrock.ui.clickgui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FuzzyAndHsvTest {
    @Test
    void subsequenceRequired() {
        assertTrue(FuzzyMatcher.score("ka", "KillAura") > 0);
        assertTrue(FuzzyMatcher.score("esp", "StorageESP") > 0);
        assertEquals(0, FuzzyMatcher.score("xyz", "KillAura"));
        assertEquals(0, FuzzyMatcher.score("aak", "KillAura"), "order matters");
        assertEquals(1, FuzzyMatcher.score("", "Anything"));
    }

    @Test
    void ranking() {
        assertTrue(FuzzyMatcher.score("le", "LightESP") > FuzzyMatcher.score("le", "HoleESP"), "word starts win (javadoc example)");
        assertTrue(FuzzyMatcher.score("ka", "KillAura") > FuzzyMatcher.score("ka", "BreakAnchor"),
                "word starts beat mid-word matches");
        assertTrue(FuzzyMatcher.score("fly", "Fly") > FuzzyMatcher.score("fly", "ElytraFly"), "prefix and short wins");
        assertTrue(FuzzyMatcher.score("sprint", "Sprint") > FuzzyMatcher.score("sprnt", "Sprint"), "consecutive beats gaps");
        assertTrue(FuzzyMatcher.score("auto totem", "AutoTotem") > 0, "spaces ignored");
    }

    @Test
    void hsvRoundTrip() {
        float[] hsv = new float[3];
        for (int c : new int[] {0xFF8B5CF6, 0xFF22D3EE, 0xFF34D399, 0xFFFF0000, 0xFF000000, 0xFFFFFFFF, 0xFF7F7F7F}) {
            Hsv.fromArgb(c, hsv);
            int back = Hsv.toRgb(hsv[0], hsv[1], hsv[2]);
            for (int shift = 0; shift <= 16; shift += 8) {
                assertEquals((c >> shift) & 255, (back >> shift) & 255, 1, String.format("channel %d of %08X", shift, c));
            }
        }
        Hsv.fromArgb(0xFFFF0000, hsv);
        assertEquals(0, hsv[0], 1e-6);
        assertEquals(1, hsv[1], 1e-6);
        assertEquals(0xFF00FF00, Hsv.toRgb(1 / 3f, 1, 1));
    }
}
