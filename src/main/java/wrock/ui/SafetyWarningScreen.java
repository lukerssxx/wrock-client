package wrock.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Shown once per connection when the player joins a server the {@link wrock.core.SafetyGate}
 * blocks. Purely informational: it explains why every cheat module is locked and how to
 * whitelist a server you own. Closing it returns to the game with modules still off.
 */
public final class SafetyWarningScreen extends Screen {
    private final String address;
    private final String configPath;

    public SafetyWarningScreen(String address, String configPath) {
        super(Component.literal("Wrock Client is locked on this server"));
        this.address = address == null ? "unknown address" : address;
        this.configPath = configPath;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(CommonComponents.GUI_CONTINUE, b -> onClose())
                .bounds(width / 2 - 100, height / 2 + 50, 200, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int cx = width / 2;
        int y = height / 2 - 60;
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), cx, y, 0xFFFFFFFF);
        y += 20;
        g.drawCenteredString(font, Component.literal(address).withStyle(ChatFormatting.WHITE), cx, y, 0xFFFFFFFF);
        y += 18;
        g.drawCenteredString(font, "Every cheat module is disabled and can't be turned on.", cx, y, 0xFFD1D5DB);
        y += 12;
        g.drawCenteredString(font, "Cheats only work in singleplayer, LAN worlds you host,", cx, y, 0xFFD1D5DB);
        y += 12;
        g.drawCenteredString(font, "or servers you own and add to the whitelist in:", cx, y, 0xFFD1D5DB);
        y += 14;
        g.drawCenteredString(font, configPath, cx, y, 0xFF9CA3AF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
