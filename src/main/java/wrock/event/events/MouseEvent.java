package wrock.event.events;

import wrock.event.CancellableEvent;

/**
 * Mouse button input for the game window, posted before vanilla handles it
 * ({@code MouseHandler.onButton}). Cancelling hides the click from vanilla. Reused instance.
 */
public final class MouseEvent extends CancellableEvent {
    private static final MouseEvent INSTANCE = new MouseEvent();

    private int button;
    private int action;
    private int modifiers;

    private MouseEvent() {
    }

    /** Resets and returns the shared instance. */
    public static MouseEvent of(int button, int action, int modifiers) {
        INSTANCE.resetCancelled();
        INSTANCE.button = button;
        INSTANCE.action = action;
        INSTANCE.modifiers = modifiers;
        return INSTANCE;
    }

    /** @return GLFW mouse button (0 = left, 1 = right, 2 = middle) */
    public int button() { return button; }
    /** @return 1 for press, 0 for release */
    public int action() { return action; }
    /** @return GLFW modifier bit set */
    public int modifiers() { return modifiers; }
}
