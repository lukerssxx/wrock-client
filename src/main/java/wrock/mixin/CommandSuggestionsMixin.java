package wrock.mixin;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.command.CommandManager;
import wrock.core.WrockClient;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Target: {@code CommandSuggestions.updateCommandInfo()} (chat-box suggestions), HEAD,
 * cancellable.
 *
 * <p>When the input is a Wrock command ({@code .} then a letter, or just {@code .}), the
 * suggestions come from Wrock's dispatcher. {@code currentParse} is deliberately left null:
 * vanilla's usage-hint code reads it with its own {@code ClientSuggestionProvider} and would
 * hand that to Wrock's command tree, which would break. Wrock commands therefore show the
 * suggestion list but no gray usage hint.</p>
 */
@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixin {
    @Shadow @Final EditBox input;
    @Shadow @Final Minecraft minecraft;
    @Shadow private ParseResults<ClientSuggestionProvider> currentParse;
    @Shadow private CompletableFuture<Suggestions> pendingSuggestions;
    @Shadow boolean keepSuggestions;
    @Shadow @Final private List<FormattedCharSequence> commandUsage;

    @Shadow public abstract void showSuggestions(boolean narrateFirst);

    @Shadow public abstract void hide();

    @Shadow public abstract boolean isVisible();

    @Inject(method = "updateCommandInfo", at = @At("HEAD"), cancellable = true)
    private void wrock$suggest(CallbackInfo ci) {
        String text = input.getValue();
        if (!WrockClient.isReady() || !(text.equals(CommandManager.PREFIX) || CommandManager.isCommand(text))) {
            return;
        }
        ci.cancel();
        currentParse = null;
        if (!keepSuggestions) {
            input.setSuggestion(null);
            hide();
        }
        commandUsage.clear();
        if (isVisible() && keepSuggestions) {
            return; // the user is cycling through the open list with Tab
        }
        CompletableFuture<Suggestions> future = WrockClient.get().commands()
                .suggest(text, input.getCursorPosition(), WrockClient.get().chatSource());
        pendingSuggestions = future;
        future.thenRun(() -> {
            if (pendingSuggestions == future && minecraft.options.autoSuggestions().get()) {
                showSuggestions(false);
            }
        });
    }
}
