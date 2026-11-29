package wrock.module.render;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.event.events.TickEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BlockListSetting;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.NumberSetting;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Boxes around every block in a list (ores, spawners, portals...), scanned off-thread. */
@Module.Info(name = "BlockESP", description = "Highlights chosen blocks through walls.", category = Category.RENDER)
public final class BlockEsp extends Module {
    private final BlockListSetting blocks = add(new BlockListSetting("Blocks", "Blocks to highlight",
            Set.of("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris", "minecraft:spawner")));
    private final ColorSetting color = add(new ColorSetting("Color", "", 0xFF22D3EE, true));
    private final NumberSetting radius = add(new NumberSetting("Radius", "", 64, 8, 256, 8));
    private final BoolSetting throughWalls = add(new BoolSetting("Through walls", "", true));
    private final BoolSetting fill = add(new BoolSetting("Fill", "", true));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", "Lines to each block", false));
    private final NumberSetting max = add(new NumberSetting("Max rendered", "", 500, 20, 5000, 20));
    private final BlockMatchRenderer engine = new BlockMatchRenderer("BlockESP");

    public BlockEsp() {
        blocks.onChange((o, n) -> engine.setBlocks(resolve()));
    }

    private Set<Block> resolve() {
        Set<Block> set = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Block b : BuiltInRegistries.BLOCK) {
            if (blocks.containsId(BuiltInRegistries.BLOCK.getKey(b).toString())) {
                set.add(b);
            }
        }
        return Collections.unmodifiableSet(set);
    }

    @Override
    protected void onEnable() {
        engine.setBlocks(resolve());
        engine.activate();
    }

    @Override
    protected void onDisable() {
        engine.deactivate();
    }

    @Override
    public String suffix() { return Integer.toString(engine.found); }

    @Subscribe
    private void onTick(TickEvent.Post e) {
        engine.tick(radius.value());
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        engine.render(e.renderer(), radius.value(), color.argb(), throughWalls.isOn(), fill.isOn(), tracers.isOn(), max.intValue());
    }
}
