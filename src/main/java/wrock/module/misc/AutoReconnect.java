package wrock.module.misc;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import wrock.event.Subscribe;
import wrock.event.events.TickEvent;
import wrock.event.events.WorldChangeEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

/**
 * Reconnects to the last server after a disconnect. The disconnect screen gets a button showing
 * the countdown ("Reconnecting in 5 s") that reconnects at once when clicked; leaving the screen
 * cancels. Stops after "Max attempts" tries in a row; a successful join resets the count.
 * Singleplayer worlds never show this screen, so it only ever applies to servers.
 */
@Module.Info(name = "AutoReconnect", description = "Reconnects to the server after you get disconnected.",
        category = Category.MISC, cheat = false)
public final class AutoReconnect extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay", "Seconds before reconnecting", 5, 1, 60, 1));
    private final NumberSetting maxAttempts = add(new NumberSetting("Max attempts", "Tries in a row before giving up", 5, 1, 50, 1));
    private ServerData server;
    private int attempts;
    private int ticksLeft = -1;
    private Button button;

    public AutoReconnect() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof DisconnectedScreen) || !isEnabled() || server == null) {
                button = null;
                return;
            }
            ticksLeft = attempts < maxAttempts.intValue() ? delay.intValue() * 20 : -1;
            button = Button.builder(label(), b -> reconnect()).bounds(w / 2 - 100, h - 32, 200, 20).build();
            Screens.getButtons(screen).add(button);
        });
    }

    @Override
    protected void onEnable() {
        server = Minecraft.getInstance().getCurrentServer();
    }

    @Subscribe
    private void onWorld(WorldChangeEvent e) {
        if (e.level() != null) {
            ServerData current = Minecraft.getInstance().getCurrentServer();
            if (current != null) {
                server = current;
                attempts = 0;
            }
        }
    }

    @Subscribe
    private void onTick(TickEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof DisconnectedScreen) || button == null || ticksLeft < 0) {
            return;
        }
        if (--ticksLeft <= 0) {
            reconnect();
        } else if (ticksLeft % 20 == 0) {
            button.setMessage(label());
        }
    }

    private Component label() {
        if (attempts >= maxAttempts.intValue()) {
            return Component.literal("Reconnect (gave up after " + attempts + " tries)");
        }
        return Component.literal("Reconnect now (auto in " + secondsLeft(ticksLeft) + " s)");
    }

    private void reconnect() {
        Minecraft mc = Minecraft.getInstance();
        if (server == null) {
            return;
        }
        attempts++;
        ticksLeft = -1;
        button = null;
        ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc,
                ServerAddress.parseString(server.ip), server, false, null);
    }

    /** @return seconds shown on the button for a tick count (rounded up) */
    static int secondsLeft(int ticks) {
        return (Math.max(0, ticks) + 19) / 20;
    }
}
