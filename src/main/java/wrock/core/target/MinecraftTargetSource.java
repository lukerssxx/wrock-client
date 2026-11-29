package wrock.core.target;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import wrock.core.rotation.RotationManager;
import wrock.core.social.FriendManager;

import java.util.List;

/**
 * {@link TargetManager.Source} over the client level.
 *
 * <p>Classification: {@link Player} is PLAYER, {@link Enemy} is HOSTILE, any other {@link Mob}
 * is PASSIVE, and everything else (armor stands, items, projectiles) is OTHER and never
 * targeted. The FOV cone uses the server-side rotation from {@link RotationManager} when one is
 * active, so a module that's already turning keeps its target.</p>
 *
 * <p>Line of sight raycasts eye to hitbox center, then the top, then the bottom (with a small
 * inset), so a target half behind a block still counts.</p>
 */
public final class MinecraftTargetSource implements TargetManager.Source {
    private final RotationManager rotations;
    private final FriendManager friends;
    private LocalPlayer player;
    private ClientLevel level;
    private Vec3 eye;

    public MinecraftTargetSource(RotationManager rotations, FriendManager friends) {
        this.rotations = rotations;
        this.friends = friends;
    }

    /** Binds to the current player and level. Call before each query; false if not in a world. */
    public boolean prepare() {
        Minecraft mc = Minecraft.getInstance();
        player = mc.player;
        level = mc.level;
        if (player == null || level == null) {
            return false;
        }
        eye = player.getEyePosition();
        return true;
    }

    @Override public double eyeX() { return eye.x; }
    @Override public double eyeY() { return eye.y; }
    @Override public double eyeZ() { return eye.z; }

    @Override
    public double yaw() {
        return rotations.isIdle() ? player.getYRot() : rotations.serverYaw();
    }

    @Override
    public double pitch() {
        return rotations.isIdle() ? player.getXRot() : rotations.serverPitch();
    }

    @Override
    public int collect(List<Candidate> pool) {
        int n = 0;
        for (Entity e : level.entitiesForRendering()) {
            if (e == player || !(e instanceof LivingEntity living) || e instanceof ArmorStand) {
                continue;
            }
            if (n == pool.size()) {
                pool.add(new Candidate());
            }
            Candidate c = pool.get(n++);
            c.handle = e;
            c.kind = e instanceof Player ? Candidate.Kind.PLAYER
                    : e instanceof Enemy ? Candidate.Kind.HOSTILE
                    : e instanceof Mob ? Candidate.Kind.PASSIVE
                    : Candidate.Kind.OTHER;
            c.alive = living.isAlive() && living.getHealth() > 0;
            c.invisible = living.isInvisible();
            c.friend = e instanceof Player p && friends.isFriend(p.getGameProfile().name());
            c.health = living.getHealth() + living.getAbsorptionAmount();
            c.armor = living.getArmorValue();
            c.hurtTime = living.hurtTime;
            AABB box = e.getBoundingBox();
            c.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        }
        return n;
    }

    @Override
    public boolean canSee(Candidate c) {
        double cx = c.centerX();
        double cz = c.centerZ();
        double inset = (c.maxY - c.minY) * 0.1;
        return clear(cx, c.centerY(), cz) || clear(cx, c.maxY - inset, cz) || clear(cx, c.minY + inset, cz);
    }

    private boolean clear(double x, double y, double z) {
        HitResult hit = level.clip(new ClipContext(eye, new Vec3(x, y, z), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }
}
