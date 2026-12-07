package wrock.module.misc;

import net.minecraft.ChatFormatting;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import wrock.mixin.ChatComponentAccessor;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.EnumSetting;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Chat quality of life: a timestamp before each line, and anti-spam that folds a line repeated
 * back to back into the previous one with a counter ("Hello (x3)") instead of filling the chat.
 * Runs on every message the chat shows (players, server and Wrock's own), through
 * {@code ChatComponentMixin}.
 */
@Module.Info(name = "BetterChat", description = "Timestamps and anti-spam (repeats fold into one line).",
        category = Category.MISC, cheat = false)
public final class BetterChat extends Module {
    public enum Clock { HH_MM, HH_MM_SS }

    private final BoolSetting timestamps = add(new BoolSetting("Timestamps", "Show the time before each message", true));
    private final EnumSetting<Clock> clock = add(new EnumSetting<>("Format", "24-hour time, with or without seconds", Clock.HH_MM));
    private final BoolSetting antiSpam = add(new BoolSetting("Anti-spam", "Fold repeated lines into one with a counter", true));
    private final Folder folder = new Folder();
    /** The exact component we added last, to find it again at the top of the chat. */
    private Component lastShown;

    public BetterChat() {
        clock.visibleWhen(timestamps::isOn);
    }

    @Override
    protected void onDisable() {
        folder.reset();
        lastShown = null;
    }

    /** Called with every message about to be added to the chat; returns what to add instead. */
    public Component process(ChatComponent chat, Component message) {
        int count = 1;
        if (antiSpam.isOn()) {
            count = folder.next(message.getString());
            List<GuiMessage> all = ((ChatComponentAccessor) chat).wrock$allMessages();
            if (count > 1 && !all.isEmpty() && all.get(0).content() == lastShown) {
                all.remove(0); // replace the previous copy instead of stacking another line
                ((ChatComponentAccessor) chat).wrock$refreshTrimmedMessages();
            } else if (count > 1) {
                count = folder.restart(); // the previous copy isn't on top any more
            }
        }
        MutableComponent out = Component.empty();
        if (timestamps.isOn()) {
            out.append(Component.literal(timestamp(LocalTime.now(), clock.get()) + " ").withStyle(ChatFormatting.DARK_GRAY));
        }
        out.append(message);
        if (count > 1) {
            out.append(Component.literal(" (x" + count + ")").withStyle(ChatFormatting.GRAY));
        }
        lastShown = out;
        return out;
    }

    static String timestamp(LocalTime time, Clock clock) {
        return "[" + time.format(DateTimeFormatter.ofPattern(clock == Clock.HH_MM ? "HH:mm" : "HH:mm:ss")) + "]";
    }

    /** Counts back-to-back repeats of the same text. Plain Java, unit-tested. */
    static final class Folder {
        private String last;
        private int count;

        /** @return how many times in a row this text has now been seen (1 = new) */
        int next(String text) {
            if (text.equals(last)) {
                count++;
            } else {
                last = text;
                count = 1;
            }
            return count;
        }

        /** Starts counting the current text from 1 again. @return 1 */
        int restart() {
            count = 1;
            return count;
        }

        void reset() {
            last = null;
            count = 0;
        }
    }
}
