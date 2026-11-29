package wrock.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import wrock.core.WrockClient;
import wrock.setting.BoolSetting;
import wrock.setting.ColorSetting;
import wrock.setting.MultiSetting;
import wrock.setting.NumberSetting;
import wrock.setting.Setting;

import java.util.List;
import java.util.Set;

/**
 * Shared "which entities, which colors, how far" settings for the entity render modules
 * (ESP, Tracers, Nametags, Chams, Skeleton, HealthBars). Each module owns its own instance and
 * registers the settings with {@code settings().forEach(this::add)}.
 */
public final class EntityTargets {
    public static final String PLAYERS = "Players";
    public static final String MONSTERS = "Monsters";
    public static final String ANIMALS = "Animals";
    public static final String ITEMS = "Items";

    public final MultiSetting types;
    public final BoolSetting invisibles = new BoolSetting("Invisibles", "Include invisible entities", true);
    public final NumberSetting range = new NumberSetting("Range", "Max distance in blocks", 128, 8, 512, 8);
    public final ColorSetting players = new ColorSetting("Player color", "", 0xFFF87171, true);
    public final ColorSetting friends = new ColorSetting("Friend color", "", 0xFF34D399, true);
    public final ColorSetting monsters = new ColorSetting("Monster color", "", 0xFFFBBF24, true);
    public final ColorSetting animals = new ColorSetting("Animal color", "", 0xFF60A5FA, true);
    public final ColorSetting items = new ColorSetting("Item color", "", 0xFFE5E7EB, true);

    public EntityTargets(boolean withItems, Set<String> defaults) {
        this.types = new MultiSetting("Entities", "Which entities to show",
                withItems ? List.of(PLAYERS, MONSTERS, ANIMALS, ITEMS) : List.of(PLAYERS, MONSTERS, ANIMALS), defaults);
    }

    /** @return every setting, for {@code module.add} */
    public List<Setting<?>> settings() {
        return types.options().contains(ITEMS)
                ? List.of(types, invisibles, range, players, friends, monsters, animals, items)
                : List.of(types, invisibles, range, players, friends, monsters, animals);
    }

    /** @return the color for {@code e}, or 0 if it isn't targeted (or the local player) */
    public int colorFor(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player || e == mc.getCameraEntity() && !mc.gameRenderer.getMainCamera().isDetached()) {
            return 0;
        }
        if (e.isInvisible() && !invisibles.isOn()) {
            return 0;
        }
        if (mc.player != null && e.distanceToSqr(mc.player) > range.value() * range.value()) {
            return 0;
        }
        if (e instanceof Player p) {
            if (!types.isSelected(PLAYERS)) {
                return 0;
            }
            return WrockClient.get().friends().isFriend(p.getGameProfile().name()) ? friends.argb() : players.argb();
        }
        if (e instanceof ArmorStand) {
            return 0;
        }
        if (e instanceof Enemy && e instanceof LivingEntity) {
            return types.isSelected(MONSTERS) ? monsters.argb() : 0;
        }
        if (e instanceof Mob) {
            return types.isSelected(ANIMALS) ? animals.argb() : 0;
        }
        if (e instanceof ItemEntity) {
            return types.isSelected(ITEMS) ? items.argb() : 0;
        }
        return 0;
    }
}
