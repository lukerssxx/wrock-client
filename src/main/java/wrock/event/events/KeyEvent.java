package wrock.event.events;

import wrock.event.CancellableEvent;

/**
 * Raw keyboard input for the game window, posted before vanilla handles it
 * ({@code KeyboardHandler.keyPress}, see {@code KeyboardHandlerMixin}). Cancelling stops vanilla
 * (and any open screen) from seeing the key. Reused instance; client thread only.
 */
public final class KeyEvent extends CancellableEvent {
    public static final int RELEASE = 0;
    public static final int PRESS = 1;
    public static final int REPEAT = 2;

    private static final KeyEvent INSTANCE = new KeyEvent();

    private int key;
    private int scancode;
    private int action;
    private int modifiers;

    private KeyEvent() {
    }

    /** Resets and returns the shared instance. */
    public static KeyEvent of(int key, int scancode, int action, int modifiers) {
        INSTANCE.resetCancelled();
        INSTANCE.key = key;
        INSTANCE.scancode = scancode;
        INSTANCE.action = action;
        INSTANCE.modifiers = modifiers;
        return INSTANCE;
    }

    /** @return GLFW key code */
    public int key() { return key; }
    /** @return platform scancode */
    public int scancode() { return scancode; }
    /** @return {@link #PRESS}, {@link #RELEASE} or {@link #REPEAT} */
    public int action() { return action; }
    /** @return GLFW modifier bit set */
    public int modifiers() { return modifiers; }
}
