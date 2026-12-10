package wrock.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import wrock.mixin.LivingEntityAccessor;
import wrock.module.Category;
import wrock.module.Module;

/** Removes vanilla's half-second wait between jumps while holding jump (handy for pillaring and bunny hopping). */
@Module.Info(name = "NoJumpDelay", description = "No wait between jumps while holding jump.", category = Category.MOVEMENT)
public final class NoJumpDelay extends Module {
    @Override
    protected void onTick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            ((LivingEntityAccessor) p).wrock$setNoJumpDelay(0);
        }
    }
}
