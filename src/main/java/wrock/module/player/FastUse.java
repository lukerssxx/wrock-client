package wrock.module.player;

import net.minecraft.client.Minecraft;
import wrock.mixin.MinecraftInvoker;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

/**
 * Shortens vanilla's 4-tick wait between right-clicks while use is held (placing blocks,
 * throwing items). Eating and drawing a bow are unchanged; they have their own timers.
 */
@Module.Info(name = "FastUse", description = "Place blocks and use items faster.", category = Category.PLAYER)
public final class FastUse extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay", "Ticks between uses (vanilla is 4)", 0, 0, 3, 1));

    @Override
    protected void onTick() {
        MinecraftInvoker mc = (MinecraftInvoker) Minecraft.getInstance();
        if (mc.wrock$getRightClickDelay() > delay.intValue()) {
            mc.wrock$setRightClickDelay(delay.intValue());
        }
    }
}
