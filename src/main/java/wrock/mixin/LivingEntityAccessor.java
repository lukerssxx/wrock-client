package wrock.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Target: {@code LivingEntity.noJumpDelay} (private int, verified in 1.21.11): the 10-tick wait
 * between jumps while the jump key is held. Used by NoJumpDelay.
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("noJumpDelay")
    void wrock$setNoJumpDelay(int ticks);
}
