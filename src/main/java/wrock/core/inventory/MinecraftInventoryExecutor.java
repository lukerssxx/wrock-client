package wrock.core.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ClickType;

/**
 * Performs {@link InventoryClick}s through {@code MultiPlayerGameMode.handleInventoryMouseClick}
 * on the player's {@code InventoryMenu} (container id 0), which sends the same packet as a real
 * click.
 *
 * <p>Clicks only happen while the player's own menu is the open container, i.e. no chest or
 * furnace is open, and the screen is either nothing or the player inventory, and the cursor is
 * empty. Otherwise a click could land in the wrong container or drop the held stack.</p>
 */
public final class MinecraftInventoryExecutor implements InventoryManager.Executor {
    @Override
    public boolean canAct() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        return p != null && mc.gameMode != null
                && p.containerMenu == p.inventoryMenu
                && (mc.screen == null || mc.screen instanceof InventoryScreen)
                && p.inventoryMenu.getCarried().isEmpty();
    }

    @Override
    public void click(InventoryClick click) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        ClickType type = switch (click.kind()) {
            case PICKUP -> ClickType.PICKUP;
            case QUICK_MOVE -> ClickType.QUICK_MOVE;
            case SWAP -> ClickType.SWAP;
            case THROW -> ClickType.THROW;
        };
        mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, click.slot(), click.button(), type, p);
    }
}
