package wrock.setting;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.Set;

/** A list of item ids (InventoryCleaner, AutoReplenish filters). */
public final class ItemListSetting extends IdListSetting {
    public ItemListSetting(String name, String description, Set<String> defaults) {
        super(name, description, defaults);
    }

    /** @return whether {@code item}'s registry id is listed */
    public boolean contains(Item item) {
        return get().contains(BuiltInRegistries.ITEM.getKey(item).toString());
    }
}
