package wrock.mixin;

import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Target: {@code FishingHook.biting} (private, verified in 1.21.11; set on the client from the
 * synced {@code DATA_BITING} flag). Why: AutoFish reels in when a fish bites.
 */
@Mixin(FishingHook.class)
public interface FishingHookAccessor {
    @Accessor("biting")
    boolean wrock$isBiting();
}
