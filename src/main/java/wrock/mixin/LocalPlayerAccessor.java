package wrock.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Target: {@code net.minecraft.client.player.LocalPlayer}.
 * Exposes vanilla's private {@code canStartSprinting()} so Sprint uses exactly the vanilla
 * rules (hunger, item use, sneaking, elytra, water) instead of reimplementing them.
 * Accessor only, no injection.
 */
@Mixin(LocalPlayer.class)
public interface LocalPlayerAccessor {
    @Invoker("canStartSprinting")
    boolean wrock$canStartSprinting();
}
