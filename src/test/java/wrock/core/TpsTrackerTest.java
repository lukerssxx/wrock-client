package wrock.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TpsTrackerTest {
    long now;

    @Test
    void estimatesFromTimePackets() {
        TpsTracker t = new TpsTracker(() -> now);
        long game = 1000;
        for (int i = 0; i < 20; i++) {
            t.onTimeUpdate(game);
            game += 20;
            now += 2_000_000_000L; // 20 ticks per 2 s = 10 TPS
        }
        assertEquals(10, t.tps(), 0.2);
        for (int i = 0; i < 20; i++) {
            t.onTimeUpdate(game);
            game += 20;
            now += 1_000_000_000L; // back to 20 TPS
        }
        assertEquals(20, t.tps(), 0.2);
        t.reset();
        assertEquals(20, t.tps());
    }

    @Test
    void ignoresBackwardsTimeAndClamps() {
        TpsTracker t = new TpsTracker(() -> now);
        t.onTimeUpdate(100);
        now += 500_000_000L;
        t.onTimeUpdate(50); // time went backwards (e.g. /time set): ignored as a sample
        now += 100_000_000L;
        t.onTimeUpdate(1000); // absurd jump: clamped to 20
        assertTrue(t.tps() <= 20);
    }
}
