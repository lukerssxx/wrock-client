package wrock.setting;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.util.Set;

/** A list of block ids (Xray, BlockESP, Search, Nuker filters). */
public final class BlockListSetting extends IdListSetting {
    public BlockListSetting(String name, String description, Set<String> defaults) {
        super(name, description, defaults);
    }

    /** @return whether {@code block}'s registry id is listed */
    public boolean contains(Block block) {
        return get().contains(BuiltInRegistries.BLOCK.getKey(block).toString());
    }
}
