package wrock.module.player;

import net.minecraft.client.Minecraft;
import wrock.mixin.MultiPlayerGameModeAccessor;
import wrock.module.Category;
import wrock.module.Module;

/**
 * Removes vanilla's 5-tick pause after a block breaks before the next one starts, so digging a
 * tunnel goes block-to-block without a gap. Each block still takes its normal time to break.
 */
@Module.Info(name = "FastBreak", description = "No pause between breaking blocks.", category = Category.PLAYER)
public final class FastBreak extends Module {
    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode != null) {
            MultiPlayerGameModeAccessor gm = (MultiPlayerGameModeAccessor) mc.gameMode;
            if (gm.wrock$getDestroyDelay() > 0) {
                gm.wrock$setDestroyDelay(0);
            }
        }
    }
}
