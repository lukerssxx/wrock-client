package wrock.module;

import wrock.core.SafetyGate;
import wrock.event.EventBus;
import wrock.util.Profiler;

/**
 * Services a module needs, handed over by {@link ModuleManager} when it registers the module.
 * An interface so unit tests can supply fakes without a running game.
 */
public interface ModuleContext {
    EventBus bus();

    SafetyGate gate();

    Notifier notifier();

    Profiler profiler();

    /**
     * Called after a user-initiated {@link Module#setEnabled} changed state (not after
     * {@link Module#forceDisable}). The config uses it to remember which modules you want on.
     */
    default void moduleToggled(Module module, boolean enabled) {
    }
}
