package wrock.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Target: {@code Minecraft.startAttack()} and {@code startUseItem()} (private, verified in
 * 1.21.11), plus the {@code rightClickDelay} field.
 * Why: lets a module click exactly like the mouse does (same cooldown, swing, block-breaking and
 * miss handling), instead of reimplementing either path.
 */
@Mixin(Minecraft.class)
public interface MinecraftInvoker {
    @Invoker("startAttack")
    boolean wrock$startAttack();

    @Invoker("startUseItem")
    void wrock$startUseItem();

    @Accessor("rightClickDelay")
    int wrock$getRightClickDelay();

    @Accessor("rightClickDelay")
    void wrock$setRightClickDelay(int ticks);
}
