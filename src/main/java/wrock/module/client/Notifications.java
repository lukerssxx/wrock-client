package wrock.module.client;

import wrock.core.NotificationManager;
import wrock.core.WrockClient;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.NumberSetting;

/**
 * Turns toast notifications on or off and holds their options. The toasts are drawn by the
 * "Notifications" HUD element, so they can be moved in the HUD editor. Off means log-only.
 */
@Module.Info(name = "Notifications", description = "Animated toast notifications for toggles and warnings.",
        category = Category.CLIENT, cheat = false, hidden = true, defaultEnabled = true)
public final class Notifications extends Module {
    private final BoolSetting toggles = add(new BoolSetting("Toggle messages", "Notify when a module is turned on or off", true));
    private final NumberSetting duration = add(new NumberSetting("Duration", "Seconds a toast stays on screen", 2.5, 1, 10, 0.5));

    public Notifications() {
        toggles.onChange((o, n) -> manager().setShowToggles(n));
        duration.onChange((o, n) -> manager().setDurationMs((long) (n * 1000)));
    }

    private static NotificationManager manager() {
        return WrockClient.get().notifications();
    }

    @Override
    protected void onEnable() {
        manager().setEnabled(true);
        manager().setShowToggles(toggles.isOn());
        manager().setDurationMs((long) (duration.value() * 1000));
    }

    @Override
    protected void onDisable() {
        manager().setEnabled(false);
    }
}
