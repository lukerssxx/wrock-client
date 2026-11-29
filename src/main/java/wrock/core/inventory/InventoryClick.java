package wrock.core.inventory;

/**
 * One click in the player's inventory menu ({@code InventoryMenu}, container id 0).
 *
 * <p>Menu slot layout (verified for 1.21.11's {@code InventoryMenu}): 0 is the crafting result,
 * 1-4 the crafting grid, 5-8 armor (head to feet), 9-35 the main inventory, 36-44 the hotbar,
 * 45 the offhand.</p>
 *
 * @param slot   menu slot index
 * @param button mouse button, or the hotbar index (0-8) / 40 (offhand) for {@link Kind#SWAP}
 * @param kind   click type, mapped to vanilla {@code ClickType}
 */
public record InventoryClick(int slot, int button, Kind kind) {
    public enum Kind { PICKUP, QUICK_MOVE, SWAP, THROW }

    public static final int ARMOR_START = 5;
    public static final int MAIN_START = 9;
    public static final int HOTBAR_START = 36;
    public static final int OFFHAND = 45;
    /** {@code SWAP} button that targets the offhand. */
    public static final int OFFHAND_BUTTON = 40;

    public InventoryClick {
        if (slot < 0 || slot > OFFHAND) {
            throw new IllegalArgumentException("slot out of range: " + slot);
        }
        if (kind == Kind.SWAP && !((button >= 0 && button <= 8) || button == OFFHAND_BUTTON)) {
            throw new IllegalArgumentException("SWAP button must be 0-8 or 40: " + button);
        }
    }

    /** Swaps menu slot {@code slot} with hotbar index {@code hotbar} (0-8). */
    public static InventoryClick swapWithHotbar(int slot, int hotbar) {
        return new InventoryClick(slot, hotbar, Kind.SWAP);
    }

    /** Swaps menu slot {@code slot} with the offhand. */
    public static InventoryClick swapWithOffhand(int slot) {
        return new InventoryClick(slot, OFFHAND_BUTTON, Kind.SWAP);
    }

    /** Shift-clicks {@code slot}. */
    public static InventoryClick quickMove(int slot) {
        return new InventoryClick(slot, 0, Kind.QUICK_MOVE);
    }

    /** Left-clicks {@code slot} (pick up / put down). */
    public static InventoryClick pickup(int slot) {
        return new InventoryClick(slot, 0, Kind.PICKUP);
    }

    /** Drops the whole stack in {@code slot}. */
    public static InventoryClick throwStack(int slot) {
        return new InventoryClick(slot, 1, Kind.THROW);
    }

    /** @return the menu slot of hotbar index {@code i} */
    public static int hotbarSlot(int i) {
        return HOTBAR_START + i;
    }
}
