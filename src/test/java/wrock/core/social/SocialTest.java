package wrock.core.social;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SocialTest {
    @Test
    void friendsCaseInsensitiveValidatedAndDirty() {
        FriendManager f = new FriendManager();
        AtomicInteger dirty = new AtomicInteger();
        f.setDirtyListener(dirty::incrementAndGet);
        assertTrue(f.add("Notch"));
        assertFalse(f.add("notch"));
        assertFalse(f.add("has space"));
        assertFalse(f.add("waytoolongname_12345"));
        assertTrue(f.isFriend("NOTCH"));
        assertEquals(1, dirty.get());
        FriendManager g = new FriendManager();
        g.load(JsonParser.parseString(f.save().toString()).getAsJsonObject());
        assertTrue(g.isFriend("notch"));
        g.load(JsonParser.parseString("{\"friends\":[\"ok_name\", \"bad name\", 3]}").getAsJsonObject());
        assertEquals(List.of("ok_name"), List.copyOf(g.all()));
    }

    @Test
    void waypointsPerWorldAndRoundTrip() {
        WaypointManager w = new WaypointManager();
        assertNotNull(w.add("base", "sp:a", "minecraft:overworld", 1, 2, 3));
        assertNull(w.add("BASE", "sp:a", "minecraft:overworld", 0, 0, 0), "names unique per world, case-insensitive");
        assertNotNull(w.add("base", "mp:server:25565", "minecraft:the_nether", 4, 5, 6));
        assertNull(w.add("bad name", "sp:a", "minecraft:overworld", 0, 0, 0));
        assertEquals(1, w.forWorld("sp:a").size());
        WaypointManager w2 = new WaypointManager();
        w2.load(JsonParser.parseString(w.save().toString()).getAsJsonObject());
        assertEquals(w.all(), w2.all());
        w2.load(JsonParser.parseString("{\"waypoints\":[{\"name\":\"ok\",\"world\":\"sp:a\",\"x\":1,\"y\":2,\"z\":3},{\"name\":\"broken\"}]}").getAsJsonObject());
        assertEquals(1, w2.all().size());
        assertEquals("minecraft:overworld", w2.all().get(0).dimension());
        assertTrue(w2.remove("sp:a", "OK"));
        assertEquals("sp:my world", WaypointManager.worldKey(true, "My World"));
    }

    @Test
    void macrosDispatchByLineType() {
        MacroManager m = new MacroManager();
        assertNull(m.addLine(71, ".toggle Aura"));
        assertNull(m.addLine(71, "/time set day"));
        assertNull(m.addLine(71, "hello"));
        assertNotNull(m.addLine(-1, "x"));
        assertNotNull(m.addLine(71, "   "));
        List<String> ran = new ArrayList<>();
        MacroManager.Runner r = new MacroManager.Runner() {
            @Override public void clientCommand(String c) { ran.add("client:" + c); }
            @Override public void serverCommand(String c) { ran.add("server:" + c); }
            @Override public void chat(String c) { ran.add("chat:" + c); }
        };
        assertFalse(m.handleKey(71, 1, true, r), "not while a screen is open");
        assertFalse(m.handleKey(71, 0, false, r), "not on release");
        assertTrue(m.handleKey(71, 1, false, r));
        assertEquals(List.of("client:toggle Aura", "server:time set day", "chat:hello"), ran);
        for (int i = 0; i < MacroManager.MAX_LINES; i++) {
            m.addLine(72, "line " + i);
        }
        assertNotNull(m.addLine(72, "one too many"));
        MacroManager m2 = new MacroManager();
        m2.load(JsonParser.parseString(m.save().toString()).getAsJsonObject());
        assertEquals(m.all(), m2.all());
    }
}
