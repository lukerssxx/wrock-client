package wrock.setting;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * GLFW key code &lt;-&gt; name table that works without a GLFW context (commands, config, tests).
 * Codes come from {@code org.lwjgl.glfw.GLFW} and are part of GLFW's stable API.
 */
public final class KeyNames {
    private static final Map<String, Integer> BY_NAME = new HashMap<>();
    private static final Map<Integer, String> BY_CODE = new HashMap<>();

    static {
        put("NONE", KeybindSetting.UNBOUND);
        put("SPACE", 32);
        put("APOSTROPHE", 39);
        put("COMMA", 44);
        put("MINUS", 45);
        put("PERIOD", 46);
        put("SLASH", 47);
        for (int i = 0; i <= 9; i++) {
            put(Integer.toString(i), 48 + i);
        }
        put("SEMICOLON", 59);
        put("EQUAL", 61);
        for (char c = 'A'; c <= 'Z'; c++) {
            put(String.valueOf(c), c);
        }
        put("LBRACKET", 91);
        put("BACKSLASH", 92);
        put("RBRACKET", 93);
        put("GRAVE", 96);
        put("ESCAPE", 256);
        put("ENTER", 257);
        put("TAB", 258);
        put("BACKSPACE", 259);
        put("INSERT", 260);
        put("DELETE", 261);
        put("RIGHT", 262);
        put("LEFT", 263);
        put("DOWN", 264);
        put("UP", 265);
        put("PAGEUP", 266);
        put("PAGEDOWN", 267);
        put("HOME", 268);
        put("END", 269);
        put("CAPSLOCK", 280);
        put("SCROLLLOCK", 281);
        put("NUMLOCK", 282);
        put("PRINTSCREEN", 283);
        put("PAUSE", 284);
        for (int i = 1; i <= 25; i++) {
            put("F" + i, 289 + i);
        }
        for (int i = 0; i <= 9; i++) {
            put("KP" + i, 320 + i);
        }
        put("KPDECIMAL", 330);
        put("KPDIVIDE", 331);
        put("KPMULTIPLY", 332);
        put("KPSUBTRACT", 333);
        put("KPADD", 334);
        put("KPENTER", 335);
        put("KPEQUAL", 336);
        put("LSHIFT", 340);
        put("LCONTROL", 341);
        put("LALT", 342);
        put("LSUPER", 343);
        put("RSHIFT", 344);
        put("RCONTROL", 345);
        put("RALT", 346);
        put("RSUPER", 347);
        put("MENU", 348);
    }

    private KeyNames() {
    }

    private static void put(String name, int code) {
        BY_NAME.put(name, code);
        BY_CODE.putIfAbsent(code, name);
    }

    /** @return the display name for a GLFW code, e.g. {@code RSHIFT}; {@code KEY_<n>} if unnamed */
    public static String name(int code) {
        String n = BY_CODE.get(code);
        return n != null ? n : "KEY_" + code;
    }

    /** @return frequently bound key names, for suggestions */
    public static java.util.List<String> common() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (char c = 'A'; c <= 'Z'; c++) {
            out.add(String.valueOf(c));
        }
        for (int i = 1; i <= 12; i++) {
            out.add("F" + i);
        }
        out.addAll(java.util.List.of("RSHIFT", "LSHIFT", "RCONTROL", "LALT", "RALT", "TAB", "CAPSLOCK", "GRAVE",
                "INSERT", "DELETE", "HOME", "END", "PAGEUP", "PAGEDOWN", "NONE"));
        return out;
    }

    /**
     * Parses a key name (case-insensitive, {@code _}/{@code -}/spaces ignored) or a numeric code.
     *
     * @return the GLFW code, or {@link Integer#MIN_VALUE} if unrecognized
     */
    public static int parse(String text) {
        String t = text.trim().toUpperCase(Locale.ROOT).replace("_", "").replace("-", "").replace(" ", "");
        if (t.startsWith("KEY") && t.length() > 3 && t.substring(3).chars().allMatch(Character::isDigit)) {
            t = t.substring(3);
            return Integer.parseInt(t);
        }
        Integer named = BY_NAME.get(t);
        if (named != null) {
            return named;
        }
        if (t.equals("RIGHTSHIFT")) return 344;
        if (t.equals("LEFTSHIFT")) return 340;
        if (t.equals("RIGHTCTRL") || t.equals("RCTRL")) return 345;
        if (t.equals("LEFTCTRL") || t.equals("LCTRL")) return 341;
        if (t.equals("ESC")) return 256;
        if (t.equals("UNBOUND") || t.equals("UNBIND")) return KeybindSetting.UNBOUND;
        return Integer.MIN_VALUE;
    }
}
