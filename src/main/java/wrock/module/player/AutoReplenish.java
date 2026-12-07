package wrock.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import wrock.core.WrockClient;
import wrock.core.combat.Combat;
import wrock.core.inventory.InventoryClick;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.NumberSetting;

import java.util.List;

/**
 * Keeps hotbar stacks topped up from your inventory: a stack running low is refilled with the
 * same item, and a slot you just emptied gets the same item back. Clicks go through the shared
 * InventoryManager queue, so they never interleave with other modules.
 */
@Module.Info(name = "AutoReplenish", description = "Refills hotbar stacks from your inventory as you use them.", category = Category.PLAYER)
public final class AutoReplenish extends Module {
    private final NumberSetting threshold = add(new NumberSetting("Threshold", "Refill a stack at or below this many items", 8, 1, 63, 1));
    private final NumberSetting delay = add(new NumberSetting("Delay", "Ticks between checks", 4, 1, 20, 1));
    private final ItemStack[] last = new ItemStack[Combat.HOTBAR_SIZE];
    private int ticks;

    @Override
    protected void onEnable() {
        java.util.Arrays.fill(last, ItemStack.EMPTY);
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null || ticks++ % delay.intValue() != 0
                || WrockClient.get().inventory().isPending(this)) {
            return;
        }
        for (int i = 0; i < Combat.HOTBAR_SIZE; i++) {
            ItemStack now = p.getInventory().getItem(i);
            ItemStack want = now.isEmpty() ? last[i] : now;
            if (!now.isEmpty()) {
                last[i] = now.copy();
            }
            if (want.isEmpty() || !want.isStackable()
                    || !needsRefill(now.getCount(), now.isEmpty(), want.getMaxStackSize(), threshold.intValue())) {
                continue;
            }
            int from = Combat.findInventory(s -> ItemStack.isSameItemSameComponents(s, want));
            if (from < 0) {
                if (now.isEmpty()) {
                    last[i] = ItemStack.EMPTY; // none left anywhere; forget it
                }
                continue;
            }
            int hotbar = InventoryClick.hotbarSlot(i);
            List<InventoryClick> clicks = now.isEmpty()
                    ? List.of(InventoryClick.swapWithHotbar(from, i))
                    // Pick up the inventory stack, drop it on the hotbar stack (they merge), and put
                    // any leftover back where it came from.
                    : List.of(InventoryClick.pickup(from), InventoryClick.pickup(hotbar), InventoryClick.pickup(from));
            WrockClient.get().inventory().submit(this, 0, clicks);
            return; // one refill per check
        }
    }

    /** @return whether a hotbar slot should be refilled */
    static boolean needsRefill(int count, boolean empty, int maxStack, int threshold) {
        return empty || (count <= threshold && count < maxStack);
    }
}
