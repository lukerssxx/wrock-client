package wrock.module.misc;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class MiscLogicTest {
    @Test
    void chatFolderCountsBackToBackRepeats() {
        BetterChat.Folder f = new BetterChat.Folder();
        assertEquals(1, f.next("hi"));
        assertEquals(2, f.next("hi"));
        assertEquals(3, f.next("hi"));
        assertEquals(1, f.next("bye"));
        assertEquals(1, f.next("hi"), "only consecutive repeats fold");
        assertEquals(1, f.restart());
        assertEquals(2, f.next("hi"));
    }

    @Test
    void timestamps() {
        assertEquals("[09:05]", BetterChat.timestamp(LocalTime.of(9, 5, 7), BetterChat.Clock.HH_MM));
        assertEquals("[21:30:59]", BetterChat.timestamp(LocalTime.of(21, 30, 59), BetterChat.Clock.HH_MM_SS));
    }

    @Test
    void reconnectCountdownRoundsUp() {
        assertEquals(5, AutoReconnect.secondsLeft(100));
        assertEquals(5, AutoReconnect.secondsLeft(81));
        assertEquals(1, AutoReconnect.secondsLeft(1));
        assertEquals(0, AutoReconnect.secondsLeft(0));
        assertEquals(0, AutoReconnect.secondsLeft(-5));
    }
}
