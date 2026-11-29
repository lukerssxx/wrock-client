package wrock.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;

/**
 * Target: {@code net.minecraft.client.Minecraft}.
 * <ul>
 *   <li>{@code setLevel(ClientLevel)} HEAD: a new world or dimension is coming in. Clears the
 *   gate's "leaving" flag and posts {@code WorldChangeEvent(level)}.</li>
 *   <li>{@code disconnect(Screen, boolean, boolean)} HEAD: every disconnect path ends here
 *   (verified: {@code disconnectWithSavingScreen}, {@code disconnectWithProgressScreen} and
 *   {@code disconnect(Screen, boolean)} delegate to it). Force-disables cheat modules
 *   <em>before</em> the integrated server shutdown loop keeps ticking the client.</li>
 * </ul>
 * Thin: forwards to {@link WrockClient}, no logic here.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "setLevel", at = @At("HEAD"))
    private void wrock$onSetLevel(ClientLevel level, CallbackInfo ci) {
        if (WrockClient.isReady()) {
            WrockClient.get().onLevelChange(level);
        }
    }

    /**
     * {@code setScreen(Screen)} HEAD, argument rewrite: swaps a vanilla {@code TitleScreen} for
     * Wrock's menu while the MainMenu module is on (unless "Vanilla menu" was just clicked).
     */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen wrock$replaceTitle(Screen screen) {
        if (screen instanceof net.minecraft.client.gui.screens.TitleScreen && WrockClient.isReady()
                && WrockClient.get().modules().get(wrock.module.client.MainMenu.class).isEnabled()
                && !wrock.ui.menu.WrockTitleScreen.consumeVanillaBypass()) {
            return new wrock.ui.menu.WrockTitleScreen();
        }
        return screen;
    }

    /** {@code shouldEntityAppearGlowing(Entity)} HEAD: ESP's Glow mode turns on vanilla's outline pass. */
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void wrock$espGlow(net.minecraft.world.entity.Entity entity, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (WrockClient.isReady() && WrockClient.get().modules().get(wrock.module.render.Esp.class).glowColor(entity) != 0) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
    private void wrock$onDisconnect(Screen screen, boolean keepResourcePacks, boolean stopSound, CallbackInfo ci) {
        if (WrockClient.isReady()) {
            WrockClient.get().onDisconnect();
        }
    }
}
