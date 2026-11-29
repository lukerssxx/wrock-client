package wrock.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import wrock.command.CommandSource;
import wrock.util.Log;

/** Prints command output to the local chat (client-side only, never sent) with a Wrock prefix. */
public final class ChatCommandSource implements CommandSource {
    @Override public void info(String message) { print(message, ChatFormatting.GRAY); }
    @Override public void success(String message) { print(message, ChatFormatting.GREEN); }
    @Override public void error(String message) { print(message, ChatFormatting.RED); }

    private static void print(String message, ChatFormatting color) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null) {
            Log.info("[cmd] {}", message);
            return;
        }
        mc.gui.getChat().addMessage(Component.literal("Wrock").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(" » ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(message).withStyle(color)));
    }
}
