package wrock.module.perf;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import wrock.module.Category;
import wrock.module.Module;
import wrock.setting.BoolSetting;
import wrock.setting.NumberSetting;

/**
 * Frame-rate fix for crowded spots: mob farms, item piles, XP fountains. Each frame, only the
 * first {@code Max per spot} entities of the same type inside one 16×16×16 chunk section are
 * drawn; the rest are skipped. Entities still exist and tick, they just aren't rendered, and a
 * pile of 200 identical items looks the same as 16.
 *
 * <p>Never hides players, named entities, anything ridden or riding, or the camera entity. Hooked
 * in {@code wrock.mixin.EntityRenderDispatcherMixin}; counters reset at the start of each frame
 * from {@code LevelRendererMixin}.</p>
 */
@Module.Info(name = "EntityCap", description = "Draws fewer entities in crowded spots (farms, item piles) for more FPS.",
        category = Category.PERF, cheat = false)
public final class EntityCap extends Module {
    private final NumberSetting max = add(new NumberSetting("Max per spot", "Entities of one type drawn per chunk section", 16, 2, 64, 1));
    private final BoolSetting items = add(new BoolSetting("Items", "Cap dropped items", true));
    private final BoolSetting orbs = add(new BoolSetting("XP orbs", "Cap experience orbs", true));
    private final BoolSetting mobs = add(new BoolSetting("Mobs", "Cap mobs (farms)", true));

    private final Long2IntOpenHashMap counts = new Long2IntOpenHashMap();
    private int hiddenThisFrame;
    private int hiddenLastFrame;

    /** Start of a frame (LevelRenderer.renderLevel HEAD). */
    public void beginFrame() {
        hiddenLastFrame = hiddenThisFrame;
        hiddenThisFrame = 0;
        if (!counts.isEmpty()) {
            counts.clear();
        }
    }

    /** True if this entity should not be drawn this frame. Counts it either way. */
    public boolean skip(Entity e) {
        if (!capped(e)) {
            return false;
        }
        long key = key(SectionPos.asLong(e.blockPosition()), BuiltInRegistries.ENTITY_TYPE.getId(e.getType()));
        boolean hide = overCap(counts.addTo(key, 1), max.intValue());
        if (hide) {
            hiddenThisFrame++;
        }
        return hide;
    }

    private boolean capped(Entity e) {
        if (e instanceof Player || e.hasCustomName() || e.isVehicle() || e.isPassenger()
                || e == Minecraft.getInstance().getCameraEntity()) {
            return false;
        }
        return e instanceof ItemEntity ? items.isOn() : e instanceof ExperienceOrb ? orbs.isOn() : e instanceof Mob && mobs.isOn();
    }

    /** Mixes a section key and an entity type id into one map key. */
    static long key(long section, int typeId) {
        return section * 1_000_003L + typeId;
    }

    /** {@code before} is how many were already drawn in this spot this frame. */
    static boolean overCap(int before, int max) {
        return before >= max;
    }

    @Override
    protected void onDisable() {
        counts.clear();
        hiddenThisFrame = hiddenLastFrame = 0;
    }

    @Override
    public String suffix() {
        return hiddenLastFrame > 0 ? hiddenLastFrame + " hidden" : null;
    }
}
