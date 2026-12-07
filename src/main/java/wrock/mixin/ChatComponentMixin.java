package wrock.mixin;

import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import wrock.core.WrockClient;
import wrock.module.misc.BetterChat;

/**
 * Target: {@code ChatComponent.addMessage(Component, MessageSignature, GuiMessageTag)} (verified in
 * 1.21.11; the one-argument overload delegates here), HEAD, {@code @ModifyVariable} on the
 * message. Why: BetterChat adds timestamps and folds repeated lines. The chat log and the
 * narrator see the same changed line.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true)
    private Component wrock$betterChat(Component message, Component same, MessageSignature signature, GuiMessageTag tag) {
        if (!WrockClient.isReady()) {
            return message;
        }
        BetterChat chat = WrockClient.get().modules().get(BetterChat.class);
        return chat.isEnabled() ? chat.process((ChatComponent) (Object) this, message) : message;
    }
}
