package wrock.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Target: {@code MultiPlayerGameMode.destroyDelay} (private int, verified in 1.21.11): the
 * 5-tick pause vanilla adds between breaking one block and starting the next. Used by FastBreak.
 */
@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeAccessor {
    @Accessor("destroyDelay")
    int wrock$getDestroyDelay();

    @Accessor("destroyDelay")
    void wrock$setDestroyDelay(int ticks);
}
