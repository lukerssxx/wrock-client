package wrock.module.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Items;
import wrock.mixin.FishingHookAccessor;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.NumberSetting;

import java.util.Random;

/**
 * Reels in when a fish bites and casts again. Cast the first time yourself; after each catch it
 * recasts if you're still holding the rod. Each reel and recast waits a short random delay.
 * Bites are read from the bobber's synced "biting" flag, the same one vanilla uses for the dip.
 */
@Module.Info(name = "AutoFish", description = "Reels in when a fish bites and casts again.", category = Category.WORLD)
public final class AutoFish extends Module {
    private final NumberSetting reelMin = add(new NumberSetting("Reel delay min", "Ticks after the bite", 2, 0, 20, 1));
    private final NumberSetting reelMax = add(new NumberSetting("Reel delay max", "", 6, 0, 20, 1));
    private final BoolSetting recast = add(new BoolSetting("Recast", "Cast again after reeling in", true));
    private final NumberSetting castMin = add(new NumberSetting("Recast delay min", "Ticks after reeling in", 10, 2, 60, 1));
    private final NumberSetting castMax = add(new NumberSetting("Recast delay max", "", 20, 2, 60, 1));
    private final Random random = new Random();
    private int reelIn = -1;
    private int castIn = -1;

    public AutoFish() {
        castMin.visibleWhen(recast::isOn);
        castMax.visibleWhen(recast::isOn);
    }

    @Override
    protected void onEnable() {
        reelIn = -1;
        castIn = -1;
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || mc.screen != null) {
            return;
        }
        InteractionHand hand = rodHand(p);
        if (hand == null) {
            reelIn = castIn = -1;
            return;
        }
        FishingHook hook = p.fishing;
        if (hook != null && reelIn < 0 && ((FishingHookAccessor) hook).wrock$isBiting()) {
            reelIn = between(reelMin.intValue(), reelMax.intValue());
        }
        if (reelIn >= 0 && reelIn-- == 0) {
            use(mc, p, hand);
            reelIn = -1;
            castIn = recast.isOn() ? between(castMin.intValue(), castMax.intValue()) : -1;
            return;
        }
        if (castIn >= 0 && castIn-- == 0 && p.fishing == null) {
            use(mc, p, hand);
            castIn = -1;
        }
    }

    private int between(int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        return lo + random.nextInt(hi - lo + 1);
    }

    private static InteractionHand rodHand(LocalPlayer p) {
        if (p.getMainHandItem().is(Items.FISHING_ROD)) {
            return InteractionHand.MAIN_HAND;
        }
        return p.getOffhandItem().is(Items.FISHING_ROD) ? InteractionHand.OFF_HAND : null;
    }

    private static void use(Minecraft mc, LocalPlayer p, InteractionHand hand) {
        mc.gameMode.useItem(p, hand);
        p.swing(hand);
    }
}
