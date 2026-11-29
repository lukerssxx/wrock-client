package wrock.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static wrock.core.SafetyGate.Status.*;

public class SafetyGateTest {
    /** Mutable fake connection. */
    public static final class FakeProbe implements SafetyGate.ConnectionProbe {
        public boolean inWorld, hosting, lan;
        public String address;
        @Override public boolean inWorld() { return inWorld; }
        @Override public boolean hostingIntegratedServer() { return hosting; }
        @Override public boolean publishedToLan() { return lan; }
        @Override public String serverAddress() { return address; }
    }

    @Test
    void normalizeAddress() {
        assertEquals("example.com:25565", SafetyGate.normalizeAddress("Example.COM"));
        assertEquals("example.com:25565", SafetyGate.normalizeAddress(" example.com.:25565 "));
        assertEquals("1.2.3.4:25570", SafetyGate.normalizeAddress("1.2.3.4:25570"));
        assertEquals("[::1]:25565", SafetyGate.normalizeAddress("::1"));
        assertEquals("[::1]:25566", SafetyGate.normalizeAddress("[::1]:25566"));
        assertNull(SafetyGate.normalizeAddress("host:notaport"));
        assertNull(SafetyGate.normalizeAddress("host:0"));
        assertNull(SafetyGate.normalizeAddress("host:70000"));
        assertNull(SafetyGate.normalizeAddress(""));
        assertNull(SafetyGate.normalizeAddress(null));
        assertNull(SafetyGate.normalizeAddress("[::1"));
    }

    @Test
    void decisionTable() {
        Set<String> wl = Set.of("mine.example.com:25565");
        assertEquals(NOT_IN_WORLD, SafetyGate.evaluate(false, true, false, null, wl));
        assertEquals(SINGLEPLAYER, SafetyGate.evaluate(true, true, false, null, wl));
        assertEquals(LAN_HOST, SafetyGate.evaluate(true, true, true, null, wl));
        assertEquals(WHITELISTED, SafetyGate.evaluate(true, false, false, "mine.example.com:25565", wl));
        assertEquals(BLOCKED, SafetyGate.evaluate(true, false, false, "other.example.com:25565", wl));
        assertEquals(BLOCKED, SafetyGate.evaluate(true, false, false, null, wl));
        // Joining someone else's LAN world: not hosting, LAN host's IP isn't whitelisted.
        assertEquals(BLOCKED, SafetyGate.evaluate(true, false, true, "192.168.1.5:51234", wl));
    }

    @Test
    void whitelistIsStrict() {
        FakeProbe p = new FakeProbe();
        p.inWorld = true;
        SafetyGate gate = new SafetyGate(p, List.of("Example.com", "10.0.0.2:25570", "garbage:port"));
        assertEquals(Set.of("example.com:25565", "10.0.0.2:25570"), gate.whitelist());

        p.address = "example.com:25565";
        assertEquals(WHITELISTED, gate.refresh());
        p.address = "EXAMPLE.com.";
        assertEquals(WHITELISTED, gate.refresh());
        p.address = "mc.example.com";
        assertEquals(BLOCKED, gate.refresh(), "no subdomain matching");
        p.address = "example.com:25566";
        assertEquals(BLOCKED, gate.refresh(), "port must match");
        p.address = "10.0.0.2";
        assertEquals(BLOCKED, gate.refresh(), "default port differs from whitelisted 25570");
        p.address = "10.0.0.2:25570";
        assertEquals(WHITELISTED, gate.refresh());
    }

    @Test
    void cheatChecksAndTransitions() {
        FakeProbe p = new FakeProbe();
        SafetyGate gate = new SafetyGate(p, List.of());
        List<SafetyGate.Status> seen = new ArrayList<>();
        gate.addListener(seen::add);

        assertFalse(gate.allows(true), "menus are locked");
        assertTrue(gate.allows(false), "non-cheat modules always allowed");

        p.inWorld = true;
        p.hosting = true;
        assertTrue(gate.allows(true));
        p.lan = true;
        assertTrue(gate.allows(true));
        p.hosting = false;
        p.lan = false;
        p.address = "random.server.net";
        assertFalse(gate.allows(true));
        p.inWorld = false;
        gate.refresh();
        gate.refresh(); // no duplicate notification
        assertEquals(List.of(SINGLEPLAYER, LAN_HOST, BLOCKED, NOT_IN_WORLD), seen);
    }

    @Test
    void addressCacheTracksChanges() {
        FakeProbe p = new FakeProbe();
        p.inWorld = true;
        SafetyGate gate = new SafetyGate(p, List.of("a.com"));
        p.address = "a.com";
        assertEquals(WHITELISTED, gate.refresh());
        assertEquals("a.com:25565", gate.currentAddress());
        p.address = "b.com";
        assertEquals(BLOCKED, gate.refresh());
        assertEquals("b.com:25565", gate.currentAddress());
        p.address = null;
        assertEquals(BLOCKED, gate.refresh());
    }

    @Test
    void whitelistChangeReevaluates() {
        FakeProbe p = new FakeProbe();
        p.inWorld = true;
        p.address = "mine.net";
        SafetyGate gate = new SafetyGate(p, List.of());
        assertEquals(BLOCKED, gate.status());
        gate.setWhitelist(List.of("mine.net"));
        assertEquals(WHITELISTED, gate.status());
        gate.setWhitelist(List.of());
        assertEquals(BLOCKED, gate.status());
    }
}
