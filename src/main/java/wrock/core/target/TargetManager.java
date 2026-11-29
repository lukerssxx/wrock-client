package wrock.core.target;

import wrock.core.rotation.RotationMath;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Shared entity target selection (range, FOV cone, entity types, line of sight, friends, sort).
 *
 * <p>Filters run cheapest first: alive, kind, invisibility and friends, then range (eye to
 * nearest hitbox point), then the FOV cone, and last line of sight, which is the only check
 * needing a raycast and runs only on survivors. Results are sorted by {@link TargetSort} with
 * distance as the tie-break, and capped at {@link TargetQuery#maxTargets()}.</p>
 *
 * <p>The world is abstracted by {@link Source}, so this class is plain Java and unit-tested.
 * {@code MinecraftTargetSource} feeds it real entities. Client thread only.</p>
 */
public final class TargetManager {

    /** The viewer and the candidate list. */
    public interface Source {
        double eyeX();
        double eyeY();
        double eyeZ();
        /** Look direction used for the FOV cone (normally the server-side rotation). */
        double yaw();
        double pitch();

        /**
         * Fills {@code pool} with candidates (reusing its objects, growing it as needed).
         *
         * @return how many entries are valid
         */
        int collect(List<Candidate> pool);

        /** @return whether the eyes can see some part of {@code c}'s hitbox */
        boolean canSee(Candidate c);
    }

    private final List<Candidate> pool = new ArrayList<>();
    private final List<Candidate> matches = new ArrayList<>();
    private final List<Object> result = new ArrayList<>();
    private final List<Object> resultView = Collections.unmodifiableList(result);

    private static final Comparator<Candidate> BY_DISTANCE = Comparator.comparingDouble(c -> c.distanceSq);
    private static final Comparator<Candidate> BY_HEALTH =
            Comparator.<Candidate>comparingDouble(c -> c.health).thenComparing(BY_DISTANCE);
    private static final Comparator<Candidate> BY_ANGLE =
            Comparator.<Candidate>comparingDouble(c -> c.angle).thenComparing(BY_DISTANCE);
    private static final Comparator<Candidate> BY_ARMOR =
            Comparator.<Candidate>comparingInt(c -> c.armor).thenComparing(BY_DISTANCE);
    private static final Comparator<Candidate> BY_HURT_TIME =
            Comparator.<Candidate>comparingInt(c -> c.hurtTime).thenComparing(BY_DISTANCE);

    /**
     * Runs a query.
     *
     * @return entity handles, best first. The list is reused by the next call; copy it to keep it.
     */
    public List<Object> find(TargetQuery q, Source source) {
        selectCandidates(q, source);
        result.clear();
        for (Candidate c : matches) {
            result.add(c.handle);
        }
        return resultView;
    }

    /** @return the best target's handle, or null */
    public Object findBest(TargetQuery q, Source source) {
        List<Object> r = find(q, source);
        return r.isEmpty() ? null : r.get(0);
    }

    /** Same as {@link #find} but returns the candidates (with distance/angle filled in). */
    public List<Candidate> selectCandidates(TargetQuery q, Source source) {
        matches.clear();
        int n = source.collect(pool);
        double ex = source.eyeX();
        double ey = source.eyeY();
        double ez = source.eyeZ();
        double rangeSq = q.range() * q.range();
        double halfFov = q.fov() / 2.0;
        for (int i = 0; i < n; i++) {
            Candidate c = pool.get(i);
            if (!c.alive || !kindAllowed(q, c.kind)) {
                continue;
            }
            if (c.invisible && !q.invisibles()) {
                continue;
            }
            if (c.friend && q.ignoreFriends()) {
                continue;
            }
            c.distanceSq = distanceSqToBox(ex, ey, ez, c);
            if (c.distanceSq > rangeSq) {
                continue;
            }
            c.angle = RotationMath.angleTo(source.yaw(), source.pitch(), ex, ey, ez, c.centerX(), c.centerY(), c.centerZ());
            if (q.fov() < 360 && c.angle > halfFov) {
                continue;
            }
            if (!q.throughWalls() && !source.canSee(c)) {
                continue;
            }
            matches.add(c);
        }
        matches.sort(switch (q.sort()) {
            case DISTANCE -> BY_DISTANCE;
            case HEALTH -> BY_HEALTH;
            case ANGLE -> BY_ANGLE;
            case ARMOR -> BY_ARMOR;
            case HURT_TIME -> BY_HURT_TIME;
        });
        while (matches.size() > q.maxTargets()) {
            matches.remove(matches.size() - 1);
        }
        return matches;
    }

    private static boolean kindAllowed(TargetQuery q, Candidate.Kind kind) {
        return switch (kind) {
            case PLAYER -> q.players();
            case HOSTILE -> q.hostiles();
            case PASSIVE -> q.passives();
            case OTHER -> false;
        };
    }

    /** @return squared distance from a point to the nearest point of the candidate's box */
    static double distanceSqToBox(double x, double y, double z, Candidate c) {
        double dx = Math.max(Math.max(c.minX - x, 0), x - c.maxX);
        double dy = Math.max(Math.max(c.minY - y, 0), y - c.maxY);
        double dz = Math.max(Math.max(c.minZ - z, 0), z - c.maxZ);
        return dx * dx + dy * dy + dz * dz;
    }
}
