package wrock.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import wrock.core.combat.Combat;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.NumberSetting;

/**
 * Switches to the fastest hotbar tool for the block you start mining, and back when you let go.
 *
 * <p>Runs at the start of the client tick, before vanilla handles the attack key, so the swap
 * happens before the first hit. Swapping mid-break would restart the break, so it picks once per
 * block. Tools that would drop nothing (stone with a shovel) lose to ones that drop the block,
 * and nearly broken tools can be skipped.</p>
 */
@Module.Info(name = "AutoTool", description = "Picks the best tool from your hotbar for the block you mine.", category = Category.PLAYER)
public final class AutoTool extends Module {
    private final BoolSetting switchBack = add(new BoolSetting("Switch back", "Go back to your slot when you stop mining", true));
    private final BoolSetting saveTools = add(new BoolSetting("Save tools", "Skip tools that are about to break", true));
    private final NumberSetting minDurability = add(new NumberSetting("Min durability", "Uses left below which a tool is skipped", 10, 1, 100, 1));
    private final Combat.HotbarSwap swap = new Combat.HotbarSwap();
    private BlockPos target;

    public AutoTool() {
        minDurability.visibleWhen(saveTools::isOn);
    }

    @Override
    protected void onDisable() {
        swap.restore();
        target = null;
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        boolean mining = mc.screen == null && mc.options.keyAttack.isDown() && !p.getAbilities().instabuild
                && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK;
        if (!mining) {
            target = null;
            if (switchBack.isOn() && swap.isSwapped()) {
                swap.restore();
            }
            return;
        }
        BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
        if (pos.equals(target)) {
            return; // already chose for this block; swapping again would restart the break
        }
        target = pos.immutable();
        BlockState state = mc.level.getBlockState(pos);
        if (state.isAir()) {
            return;
        }
        float[] speed = new float[Combat.HOTBAR_SIZE];
        boolean[] drops = new boolean[Combat.HOTBAR_SIZE];
        boolean[] usable = new boolean[Combat.HOTBAR_SIZE];
        for (int i = 0; i < Combat.HOTBAR_SIZE; i++) {
            ItemStack s = p.getInventory().getItem(i);
            speed[i] = s.getDestroySpeed(state);
            drops[i] = !state.requiresCorrectToolForDrops() || s.isCorrectToolForDrops(state);
            usable[i] = !saveTools.isOn() || !s.isDamageableItem()
                    || s.getMaxDamage() - s.getDamageValue() > minDurability.intValue();
        }
        int best = bestSlot(speed, drops, usable, p.getInventory().getSelectedSlot());
        if (best != p.getInventory().getSelectedSlot()) {
            swap.swap(best);
        }
    }

    /**
     * @return the hotbar slot to mine with: drops the block if any slot can, then fastest; the
     *         current slot wins ties so nothing changes needlessly
     */
    static int bestSlot(float[] speed, boolean[] drops, boolean[] usable, int current) {
        int best = current;
        for (int i = 0; i < speed.length; i++) {
            if (!usable[i]) {
                continue;
            }
            boolean bestOk = usable[best];
            if (!bestOk || (drops[i] && !drops[best]) || (drops[i] == drops[best] && speed[i] > speed[best])) {
                best = i;
            }
        }
        return best;
    }
}
