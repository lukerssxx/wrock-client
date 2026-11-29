package wrock.module.combat;

import net.minecraft.world.entity.Entity;
import wrock.core.WrockClient;
import wrock.core.target.TargetQuery;
import wrock.core.target.TargetSort;
import wrock.setting.BoolSetting;
import wrock.setting.EnumSetting;
import wrock.setting.MultiSetting;
import wrock.setting.NumberSetting;
import wrock.setting.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The target settings combat modules share (range, FOV cone, entity types, walls, friends,
 * sort), turned into a {@link TargetQuery} for the {@code TargetManager}. The query is rebuilt
 * only when a setting changes, never per tick.
 */
final class TargetSettings {
    static final String PLAYERS = "Players";
    static final String HOSTILES = "Hostiles";
    static final String PASSIVES = "Passives";

    final NumberSetting range;
    final NumberSetting fov;
    final MultiSetting types;
    final BoolSetting invisibles = new BoolSetting("Invisibles", "Target invisible entities", false);
    final BoolSetting throughWalls = new BoolSetting("Through walls", "Target entities you can't see", false);
    final BoolSetting ignoreFriends = new BoolSetting("Ignore friends", "Never target friends", true);
    final EnumSetting<TargetSort> sort;
    private TargetQuery query;
    private int maxTargets = 1;
    private final List<Entity> out = new ArrayList<>();

    TargetSettings(double defaultRange, double maxRange, double defaultFov, TargetSort defaultSort) {
        range = new NumberSetting("Range", "Blocks to the nearest point of the hitbox", defaultRange, 1, maxRange, 0.1);
        fov = new NumberSetting("FOV", "Cone around your view, in degrees (360 = all around)", defaultFov, 10, 360, 5);
        types = new MultiSetting("Targets", "Which entities to target", List.of(PLAYERS, HOSTILES, PASSIVES),
                Set.of(PLAYERS, HOSTILES));
        sort = new EnumSetting<>("Priority", "Which target goes first", defaultSort);
        for (Setting<?> s : settings()) {
            s.onChange((o, n) -> query = null);
        }
    }

    List<Setting<?>> settings() {
        return List.of(range, fov, types, invisibles, throughWalls, ignoreFriends, sort);
    }

    TargetQuery query(int max) {
        if (query == null || max != maxTargets) {
            maxTargets = max;
            query = new TargetQuery(range.value(), fov.value(), types.isSelected(PLAYERS), types.isSelected(HOSTILES),
                    types.isSelected(PASSIVES), invisibles.isOn(), throughWalls.isOn(), ignoreFriends.isOn(),
                    sort.get(), max);
        }
        return query;
    }

    /** @return up to {@code max} targets, best first (reused list; copy to keep) */
    List<Entity> find(int max) {
        out.clear();
        WrockClient w = WrockClient.get();
        if (!w.targetSource().prepare()) {
            return out;
        }
        for (Object o : w.targets().find(query(max), w.targetSource())) {
            out.add((Entity) o);
        }
        return out;
    }

    /** @return the best target, or null */
    Entity best() {
        List<Entity> l = find(1);
        return l.isEmpty() ? null : l.get(0);
    }
}
