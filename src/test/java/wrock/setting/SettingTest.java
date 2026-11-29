package wrock.setting;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class SettingTest {
    enum Mode { SINGLE, SWITCH, MULTI_TARGET }

    @Test
    void numberClampsAndSnaps() {
        NumberSetting n = new NumberSetting("Range", "", 3.0, 1.0, 6.0, 0.1);
        n.set(2.34);
        assertEquals(2.3, n.value());
        n.set(99.0);
        assertEquals(6.0, n.value());
        n.set(-5.0);
        assertEquals(1.0, n.value());
        n.set(Double.NaN);
        assertEquals(1.0, n.value());
        n.set(1.0 + 0.1 * 3);
        assertEquals(1.3, n.value()); // no floating drift
        assertEquals("1.3", n.displayValue());
    }

    @Test
    void numberStepThatDoesNotDivideRangeStaysInBounds() {
        NumberSetting n = new NumberSetting("X", "", 0, 0, 10, 3);
        n.set(10.0);
        assertEquals(9.0, n.value());
        assertEquals(0.0, new NumberSetting("Y", "", -4, 0, 10, 3).value());
    }

    @Test
    void numberRejectsBadConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new NumberSetting("a", "", 0, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new NumberSetting("a", "", 0, 0, 1, 0));
    }

    @Test
    void numberFraction() {
        NumberSetting n = new NumberSetting("Speed", "", 5, 0, 10, 1);
        n.setFraction(0.26);
        assertEquals(3.0, n.value());
        assertEquals(0.3, n.fraction(), 1e-9);
    }

    @Test
    void roundTripAllTypes() {
        List<Setting<?>> a = all();
        mutate(a);
        List<Setting<?>> b = all();
        for (int i = 0; i < a.size(); i++) {
            String json = a.get(i).toJson().toString();
            assertTrue(b.get(i).fromJson(JsonParser.parseString(json)), a.get(i).name());
            assertEquals(a.get(i).get(), b.get(i).get(), a.get(i).name());
        }
    }

    private static List<Setting<?>> all() {
        List<Setting<?>> l = new ArrayList<>();
        l.add(new BoolSetting("Bool", "", false));
        l.add(new NumberSetting("Num", "", 1, 0, 10, 0.5));
        l.add(new EnumSetting<>("Enum", "", Mode.SINGLE));
        l.add(new MultiSetting("Multi", "", List.of("Players", "Mobs", "Animals"), Set.of("Players")));
        l.add(new ColorSetting("Color", "", 0xFF00FF00, true));
        l.add(new KeybindSetting("Key", "", KeybindSetting.UNBOUND));
        l.add(new StringSetting("Str", "", "hi", 32));
        l.add(new BlockListSetting("Blocks", "", Set.of("minecraft:stone")));
        l.add(new ItemListSetting("Items", "", Set.of()));
        return l;
    }

    @SuppressWarnings("unchecked")
    private static void mutate(List<Setting<?>> l) {
        ((BoolSetting) l.get(0)).set(true);
        ((NumberSetting) l.get(1)).set(7.5);
        ((EnumSetting<Mode>) l.get(2)).set(Mode.MULTI_TARGET);
        ((MultiSetting) l.get(3)).set(Set.of("Animals", "Mobs"));
        ((ColorSetting) l.get(4)).set(0x80123456);
        ((KeybindSetting) l.get(5)).set(344);
        ((StringSetting) l.get(6)).set("hello world");
        ((BlockListSetting) l.get(7)).add("diamond_ore");
        ((ItemListSetting) l.get(8)).add("minecraft:totem_of_undying");
    }

    @Test
    void badJsonKeepsValue() {
        NumberSetting n = new NumberSetting("N", "", 2, 0, 5, 1);
        assertFalse(n.fromJson(new JsonPrimitive("nope")));
        assertFalse(n.fromJson(JsonParser.parseString("[1,2]")));
        assertFalse(n.fromJson(null));
        assertEquals(2.0, n.value());
        EnumSetting<Mode> e = new EnumSetting<>("E", "", Mode.SWITCH);
        assertFalse(e.fromJson(new JsonPrimitive("NOT_A_MODE")));
        assertEquals(Mode.SWITCH, e.get());
        ColorSetting c = new ColorSetting("C", "", 0xFFFFFFFF, true);
        assertFalse(c.fromJson(new JsonPrimitive("#12")));
        BoolSetting b = new BoolSetting("B", "", true);
        assertFalse(b.fromJson(new JsonPrimitive(1)));
    }

    @Test
    void listenersFireOnlyOnRealChange() {
        List<String> log = new ArrayList<>();
        NumberSetting n = new NumberSetting("N", "", 2, 0, 5, 1);
        n.onChange((o, v) -> log.add(o + "->" + v));
        n.set(2.2); // snaps to 2: no change
        n.set(3.0);
        n.set(3.0);
        n.set(4.0);
        assertEquals(List.of("2.0->3.0", "3.0->4.0"), log);
    }

    @Test
    void visibility() {
        BoolSetting master = new BoolSetting("Master", "", false);
        NumberSetting dep = new NumberSetting("Dep", "", 1, 0, 2, 1);
        dep.visibleWhen(master::isOn);
        assertFalse(dep.isVisible());
        master.set(true);
        assertTrue(dep.isVisible());
    }

    @Test
    void enumCycleAndParse() {
        EnumSetting<Mode> e = new EnumSetting<>("Mode", "", Mode.MULTI_TARGET);
        e.cycle(true);
        assertEquals(Mode.SINGLE, e.get());
        e.cycle(false);
        assertEquals(Mode.MULTI_TARGET, e.get());
        assertTrue(e.parseAndSet("switch"));
        assertTrue(e.parseAndSet("multi target"));
        assertEquals(Mode.MULTI_TARGET, e.get());
        assertEquals("Multi Target", e.displayValue());
    }

    @Test
    void multiDropsUnknownAndKeepsDeclaredOrder() {
        MultiSetting m = new MultiSetting("T", "", List.of("Players", "Mobs", "Animals"), Set.of());
        assertTrue(m.fromJson(JsonParser.parseString("[\"animals\",\"ghosts\",\"Players\"]")));
        assertEquals(List.of("Players", "Animals"), List.copyOf(m.get()));
        assertFalse(m.parseAndSet("players,ghosts"));
        assertTrue(m.parseAndSet("all"));
        assertEquals(3, m.get().size());
        m.toggle("mobs");
        assertFalse(m.isSelected("Mobs"));
    }

    @Test
    void colorParsing() {
        assertEquals(0xFF112233, ColorSetting.parseHex("#112233"));
        assertEquals(0x80112233, ColorSetting.parseHex("80112233"));
        assertNull(ColorSetting.parseHex("#zzzzzz"));
        ColorSetting opaque = new ColorSetting("C", "", 0x00FF0000, false);
        assertEquals(0xFFFF0000, opaque.argb());
        assertEquals("#FFFF0000", opaque.displayValue());
    }

    @Test
    void keybindNames() {
        KeybindSetting k = new KeybindSetting("K", "", KeybindSetting.UNBOUND);
        assertTrue(k.parseAndSet("right_shift"));
        assertEquals(344, k.key());
        assertEquals("RSHIFT", k.displayValue());
        assertTrue(k.parseAndSet("f6"));
        assertEquals(295, k.key());
        assertTrue(k.parseAndSet("none"));
        assertFalse(k.isBound());
        assertFalse(k.parseAndSet("notakey"));
        k.set(9999);
        assertFalse(k.isBound());
    }

    @Test
    void stringStripsControlsAndCaps() {
        StringSetting s = new StringSetting("S", "", "", 5);
        s.set("ab\ncdefgh");
        assertEquals("abcde", s.get());
    }

    @Test
    void idListNormalizes() {
        BlockListSetting b = new BlockListSetting("B", "", Set.of("Diamond_Ore", "bad id", "mod:thing"));
        assertEquals(Set.of("minecraft:diamond_ore", "mod:thing"), b.get());
        assertTrue(b.containsId("diamond_ore"));
        assertFalse(b.add("not valid!"));
        assertFalse(b.parseAndSet("stone,???"));
        assertTrue(b.parseAndSet("stone, ancient_debris"));
        assertEquals(Set.of("minecraft:ancient_debris", "minecraft:stone"), b.get());
    }

    @Test
    void boolParse() {
        AtomicBoolean fired = new AtomicBoolean();
        BoolSetting b = new BoolSetting("B", "", false);
        b.onChange((o, v) -> fired.set(true));
        assertTrue(b.parseAndSet("on"));
        assertTrue(b.isOn());
        assertTrue(fired.get());
        assertTrue(b.parseAndSet("toggle"));
        assertFalse(b.isOn());
        assertFalse(b.parseAndSet("maybe"));
    }

    @Test
    void resetRestoresDefault() {
        NumberSetting n = new NumberSetting("N", "", 2, 0, 5, 1);
        n.set(5.0);
        n.reset();
        assertEquals(2.0, n.value());
    }

    enum Named { PLAIN_MODE, SPECIAL; @Override public String toString() { return this == SPECIAL ? "Max FPS" : name(); } }

    @org.junit.jupiter.api.Test
    void prettyUsesCustomEnumNames() {
        org.junit.jupiter.api.Assertions.assertEquals("Plain Mode", wrock.setting.EnumSetting.pretty(Named.PLAIN_MODE));
        org.junit.jupiter.api.Assertions.assertEquals("Max FPS", wrock.setting.EnumSetting.pretty(Named.SPECIAL));
        org.junit.jupiter.api.Assertions.assertEquals("Max FPS", wrock.setting.EnumSetting.pretty(wrock.module.perf.Performance.Preset.MAX_FPS));
        org.junit.jupiter.api.Assertions.assertEquals("Balanced", wrock.setting.EnumSetting.pretty(wrock.module.perf.Performance.Preset.BALANCED));
    }
}
