package wrock.module;

/**
 * Where module toggles and warnings are shown. In game this is the action bar
 * ({@code wrock.ui.ActionBarNotifier}). Stage 2's NotificationManager will add toast-style
 * notifications behind the same interface.
 */
public interface Notifier {
    enum Level { INFO, SUCCESS, WARNING, ERROR }

    void notify(Level level, String message);

    /** Called after a module was turned on or off. */
    default void toggled(Module module, boolean enabled) {
        notify(enabled ? Level.SUCCESS : Level.INFO, module.name() + (enabled ? " enabled" : " disabled"));
    }

    /** Discards everything (tests, headless). */
    Notifier NONE = (level, message) -> { };
}
