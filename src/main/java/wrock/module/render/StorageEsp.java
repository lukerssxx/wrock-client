package wrock.module.render;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import wrock.core.WrockClient;
import wrock.event.Subscribe;
import wrock.event.events.Render3DEvent;
import wrock.event.events.WorldChangeEvent;
import wrock.module.Category;
import wrock.module.Module;
import wrock.render.Projection;
import wrock.render.Renderer2D;
import wrock.scan.ChunkScanner;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.MultiSetting;
import wrock.setting.NumberSetting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Boxes around storage block entities. Tracked from Fabric's block-entity load/unload events (no
 * scanning): a map of position to kind, filled from loaded chunks when enabled and kept up to
 * date by the events. Chests are inset like their model.
 */
@Module.Info(name = "StorageESP", description = "Highlights chests, barrels, shulkers, furnaces and more.", category = Category.RENDER)
public final class StorageEsp extends Module {
    enum Kind { CHEST, ENDER_CHEST, BARREL, SHULKER, FURNACE, HOPPER }

    private final MultiSetting kinds = add(new MultiSetting("Types", "", List.of("Chests", "Ender chests", "Barrels", "Shulkers", "Furnaces", "Hoppers"),
            Set.of("Chests", "Ender chests", "Barrels", "Shulkers")));
    private final NumberSetting radius = add(new NumberSetting("Radius", "", 96, 8, 256, 8));
    private final BoolSetting fill = add(new BoolSetting("Fill", "", true));
    private final ColorSetting chest = add(new ColorSetting("Chest color", "", 0xFFFFB347, true));
    private final ColorSetting ender = add(new ColorSetting("Ender color", "", 0xFFB76BFF, true));
    private final ColorSetting barrel = add(new ColorSetting("Barrel color", "", 0xFFC08552, true));
    private final ColorSetting shulker = add(new ColorSetting("Shulker color", "", 0xFFF472B6, true));
    private final ColorSetting furnace = add(new ColorSetting("Furnace color", "", 0xFF9CA3AF, true));
    private final ColorSetting hopper = add(new ColorSetting("Hopper color", "", 0xFF64748B, true));
    private final Map<BlockPos, Kind> tracked = new HashMap<>();
    private static boolean listenersRegistered;

    public StorageEsp() {
        if (!listenersRegistered) {
            listenersRegistered = true;
            ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, level) -> {
                StorageEsp s = WrockClient.isReady() ? WrockClient.get().modules().get(StorageEsp.class) : null;
                if (s != null && s.isEnabled()) {
                    s.track(be);
                }
            });
            ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, level) -> {
                StorageEsp s = WrockClient.isReady() ? WrockClient.get().modules().get(StorageEsp.class) : null;
                if (s != null) {
                    s.tracked.remove(be.getBlockPos());
                }
            });
        }
    }

    static Kind kindOf(BlockEntity be) {
        if (be instanceof EnderChestBlockEntity) return Kind.ENDER_CHEST;
        if (be instanceof ChestBlockEntity) return Kind.CHEST;
        if (be instanceof BarrelBlockEntity) return Kind.BARREL;
        if (be instanceof ShulkerBoxBlockEntity) return Kind.SHULKER;
        if (be instanceof AbstractFurnaceBlockEntity) return Kind.FURNACE;
        if (be instanceof HopperBlockEntity || be instanceof DispenserBlockEntity) return Kind.HOPPER;
        return null;
    }

    private void track(BlockEntity be) {
        Kind k = kindOf(be);
        if (k != null) {
            tracked.put(be.getBlockPos().immutable(), k);
        }
    }

    @Override
    protected void onEnable() {
        tracked.clear();
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (long key : WrockClient.get().scans().loadedChunks()) {
            LevelChunk c = level.getChunkSource().getChunk(ChunkScanner.keyX(key), ChunkScanner.keyZ(key), ChunkStatus.FULL, false);
            if (c != null) {
                c.getBlockEntities().values().forEach(this::track);
            }
        }
    }

    @Override
    protected void onDisable() {
        tracked.clear();
    }

    @Override
    public String suffix() { return Integer.toString(tracked.size()); }

    @Subscribe
    private void onWorld(WorldChangeEvent e) {
        tracked.clear();
    }

    private int color(Kind k) {
        return switch (k) {
            case CHEST -> kinds.isSelected("Chests") ? chest.argb() : 0;
            case ENDER_CHEST -> kinds.isSelected("Ender chests") ? ender.argb() : 0;
            case BARREL -> kinds.isSelected("Barrels") ? barrel.argb() : 0;
            case SHULKER -> kinds.isSelected("Shulkers") ? shulker.argb() : 0;
            case FURNACE -> kinds.isSelected("Furnaces") ? furnace.argb() : 0;
            case HOPPER -> kinds.isSelected("Hoppers") ? hopper.argb() : 0;
        };
    }

    @Subscribe
    private void on3D(Render3DEvent e) {
        var p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        double r2 = radius.value() * radius.value();
        for (Map.Entry<BlockPos, Kind> en : tracked.entrySet()) {
            int c = color(en.getValue());
            if (c == 0) {
                continue;
            }
            BlockPos b = en.getKey();
            if (p.distanceToSqr(b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5) > r2) {
                continue;
            }
            double in = en.getValue() == Kind.CHEST || en.getValue() == Kind.ENDER_CHEST ? 0.0625 : 0;
            double x1 = b.getX() + in, y1 = b.getY(), z1 = b.getZ() + in;
            double x2 = b.getX() + 1 - in, y2 = b.getY() + 1 - (in > 0 ? 0.125 : 0), z2 = b.getZ() + 1 - in;
            if (!Projection.visible(x1, y1, z1, x2, y2, z2)) {
                continue;
            }
            if (fill.isOn()) {
                e.renderer().filledBox(x1, y1, z1, x2, y2, z2, Renderer2D.alpha(c, 50), true);
            }
            e.renderer().box(x1, y1, z1, x2, y2, z2, c, true);
        }
    }
}
