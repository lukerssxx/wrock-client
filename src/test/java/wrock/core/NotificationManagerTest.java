package wrock.core;

import org.junit.jupiter.api.Test;
import wrock.module.Notifier;

import static org.junit.jupiter.api.Assertions.*;

class NotificationManagerTest {
    long now = 10_000;
    final NotificationManager nm = new NotificationManager(() -> now);
    final NotificationManager.Toast[] buf = new NotificationManager.Toast[NotificationManager.MAX_VISIBLE];

    @Test
    void stacksNewestFirstAndCaps() {
        for (int i = 0; i < 7; i++) {
            nm.notify(Notifier.Level.INFO, "m" + i);
        }
        assertEquals(NotificationManager.MAX_VISIBLE, nm.snapshot(buf));
        assertEquals("m6", buf[0].message());
        assertEquals("m2", buf[4].message());
    }

    @Test
    void repeatedMessageRestartsInsteadOfStacking() {
        nm.notify(Notifier.Level.SUCCESS, "Sprint enabled");
        now += 1000;
        nm.notify(Notifier.Level.SUCCESS, "Sprint enabled");
        assertEquals(1, nm.count());
        assertEquals(1.0, nm.slide(buf[0] = snapshotFirst()), 1e-9, "no replayed slide-in (no flicker)");
        nm.notify(Notifier.Level.INFO, "Sprint disabled");
        assertEquals(2, nm.count());
    }

    private NotificationManager.Toast snapshotFirst() {
        nm.snapshot(buf);
        return buf[0];
    }

    @Test
    void expiresAndAnimates() {
        nm.setDurationMs(1000);
        nm.notify(Notifier.Level.WARNING, "w");
        NotificationManager.Toast t = snapshotFirst();
        assertEquals(0.0, nm.slide(t), 1e-9);
        now += NotificationManager.ANIM_MS / 2;
        double mid = nm.slide(t);
        assertTrue(mid > 0.5 && mid < 1, "ease-out: more than halfway at half time");
        now += NotificationManager.ANIM_MS;
        assertEquals(1.0, nm.slide(t), 1e-9);
        assertTrue(nm.remaining(t) < 1 && nm.remaining(t) > 0);
        now = 10_000 + 1000 - NotificationManager.ANIM_MS / 2;
        assertTrue(nm.slide(t) < 1, "slides out at the end");
        now = 10_000 + 1000;
        assertEquals(0, nm.count());
    }

    @Test
    void disabledOnlyLogs() {
        nm.setEnabled(false);
        nm.notify(Notifier.Level.INFO, "x");
        assertEquals(0, nm.count());
        nm.setEnabled(true);
        nm.notify(Notifier.Level.INFO, "y");
        assertEquals(1, nm.count());
    }
}
