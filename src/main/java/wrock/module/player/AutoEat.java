package wrock.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import wrock.core.combat.Combat;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.EnumSetting;
import wrock.setting.NumberSetting;

/**
 * Eats from the hotbar when hunger drops to the threshold, then switches back.
 *
 * <p>Eating starts with {@code MultiPlayerGameMode.useItem} (so it never opens a chest you're
 * looking at) and continues while the use key is held, exactly as if you held right-click. The
 * key is released the tick eating ends, before vanilla's input handling can start another use.
 * Foods with bad effects (rotten flesh, spider eyes, pufferfish, poisonous potatoes, chorus
 * fruit, suspicious stew) are skipped unless allowed.</p>
 */
@Module.Info(name = "AutoEat", description = "Eats from your hotbar when you get hungry.", category = Category.PLAYER)
public final class AutoEat extends Module {
    public enum Prefer { SATURATION, HUNGER }

    private final NumberSetting threshold = add(new NumberSetting("Hunger", "Eat at or below this many hunger points (20 = full)", 16, 1, 19, 1));
    private final EnumSetting<Prefer> prefer = add(new EnumSetting<>("Prefer", "Which food to pick first", Prefer.SATURATION));
    private final BoolSetting badFood = add(new BoolSetting("Allow bad food", "Also eat food with harmful effects", false));
    private final Combat.HotbarSwap swap = new Combat.HotbarSwap();
    private boolean eating;
    private boolean started;
    private int ticks;

    @Override
    protected void onDisable() {
        stop();
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null) {
            return;
        }
        if (eating) {
            ticks++;
            if (p.isUsingItem()) {
                started = true;
            }
            // Done (or interrupted, or a screen opened, or it never started).
            if ((started && !p.isUsingItem()) || mc.screen != null || ticks > 80 || (!started && ticks > 5)) {
                stop();
            }
            return;
        }
        if (mc.screen != null || p.isUsingItem() || p.getAbilities().instabuild
                || p.getFoodData().getFoodLevel() > threshold.intValue()) {
            return;
        }
        int slot = bestFood(p);
        if (slot < 0) {
            return;
        }
        swap.swap(slot);
        mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
        mc.options.keyUse.setDown(true);
        eating = true;
        started = false;
        ticks = 0;
    }

    private void stop() {
        Minecraft mc = Minecraft.getInstance();
        if (eating) {
            mc.options.keyUse.setDown(false);
        }
        eating = false;
        swap.restore();
    }

    private int bestFood(LocalPlayer p) {
        int best = -1;
        float bestScore = 0;
        for (int i = 0; i < Combat.HOTBAR_SIZE; i++) {
            ItemStack s = p.getInventory().getItem(i);
            FoodProperties food = s.get(DataComponents.FOOD);
            if (food == null || (!badFood.isOn() && isBadFood(s))) {
                continue;
            }
            float score = score(food.nutrition(), food.saturation(), prefer.get());
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    /** @return how good a food is for the preference (higher is better) */
    static float score(int nutrition, float saturation, Prefer prefer) {
        return prefer == Prefer.SATURATION ? saturation * 10 + nutrition : nutrition * 10 + saturation;
    }

    static boolean isBadFood(ItemStack s) {
        return s.is(Items.ROTTEN_FLESH) || s.is(Items.SPIDER_EYE) || s.is(Items.PUFFERFISH) || s.is(Items.POISONOUS_POTATO)
                || s.is(Items.CHORUS_FRUIT) || s.is(Items.SUSPICIOUS_STEW);
    }
}
