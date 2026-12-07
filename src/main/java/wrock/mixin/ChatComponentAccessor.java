package wrock.mixin;

import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/**
 * Target: {@code ChatComponent.allMessages} (newest first) and the private
 * {@code refreshTrimmedMessages()} (verified in 1.21.11).
 * Why: BetterChat's anti-spam folds a repeated line into the previous one, so it removes that
 * message and rebuilds the wrapped display lines.
 */
@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {
    @Accessor("allMessages")
    List<GuiMessage> wrock$allMessages();

    @Invoker("refreshTrimmedMessages")
    void wrock$refreshTrimmedMessages();
}
