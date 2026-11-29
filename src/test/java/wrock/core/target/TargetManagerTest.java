package wrock.core.target;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TargetManagerTest {
    /** Viewer at origin (eyes at y=1.62) looking toward +Z (yaw 0). */
    static final class FakeSource implements TargetManager.Source {
        final List<Candidate> world = new ArrayList<>();
        final Set<String> blocked = new HashSet<>();
        int losChecks;
        double yaw;

        Candidate add(String id, Candidate.Kind kind, double x, double z) {
            Candidate c = new Candidate();
            c.handle = id;
            c.kind = kind;
            c.alive = true;
            c.health = 20;
            c.box(x - 0.3, 0, z - 0.3, x + 0.3, 1.8, z + 0.3);
            world.add(c);
            return c;
        }

        @Override public double eyeX() { return 0; }
        @Override public double eyeY() { return 1.62; }
        @Override public double eyeZ() { return 0; }
        @Override public double yaw() { return yaw; }
        @Override public double pitch() { return 0; }

        @Override
        public int collect(List<Candidate> pool) {
            pool.clear();
            pool.addAll(world);
            return world.size();
        }

        @Override
        public boolean canSee(Candidate c) {
            losChecks++;
            return !blocked.contains((String) c.handle);
        }
    }

    static TargetQuery q(double range, double fov, TargetSort sort, int max) {
        return new TargetQuery(range, fov, true, true, false, false, false, true, sort, max);
    }

    final TargetManager tm = new TargetManager();
    final FakeSource src = new FakeSource();

    @Test
    void filtersByKindAliveInvisibleAndFriends() {
        src.add("player", Candidate.Kind.PLAYER, 0, 3);
        src.add("zombie", Candidate.Kind.HOSTILE, 0, 4);
        src.add("cow", Candidate.Kind.PASSIVE, 0, 2);
        src.add("stand", Candidate.Kind.OTHER, 0, 1);
        src.add("dead", Candidate.Kind.HOSTILE, 0, 2).alive = false;
        src.add("ghost", Candidate.Kind.HOSTILE, 0, 2).invisible = true;
        src.add("buddy", Candidate.Kind.PLAYER, 0, 2).friend = true;
        assertEquals(List.of("player", "zombie"), tm.find(q(10, 360, TargetSort.DISTANCE, 10), src));

        TargetQuery withFriends = new TargetQuery(10, 360, true, true, true, true, false, false, TargetSort.DISTANCE, 10);
        assertEquals(List.of("cow", "ghost", "buddy", "player", "zombie"), tm.find(withFriends, src));
    }

    @Test
    void rangeUsesNearestPointOfHitbox() {
        // Center at z=3.25, box front face at z=2.95: within 3.0 range only via the box.
        src.add("edge", Candidate.Kind.HOSTILE, 0, 3.25);
        src.add("far", Candidate.Kind.HOSTILE, 0, 3.5);
        assertEquals(List.of("edge"), tm.find(q(3.0, 360, TargetSort.DISTANCE, 10), src));
    }

    @Test
    void fovCone() {
        src.add("ahead", Candidate.Kind.HOSTILE, 0, 5);
        src.add("left", Candidate.Kind.HOSTILE, 5, 0.01);
        src.add("behind", Candidate.Kind.HOSTILE, 0, -5);
        assertEquals(List.of("ahead"), tm.find(q(10, 60, TargetSort.DISTANCE, 10), src));
        assertEquals(3, tm.find(q(10, 360, TargetSort.DISTANCE, 10), src).size());
        src.yaw = 90; // now looking toward -X
        src.world.clear();
        src.add("west", Candidate.Kind.HOSTILE, -5, 0);
        src.add("east", Candidate.Kind.HOSTILE, 5, 0);
        assertEquals(List.of("west"), tm.find(q(10, 90, TargetSort.DISTANCE, 10), src));
    }

    @Test
    void lineOfSightRunsLastAndOnlyOnSurvivors() {
        src.add("visible", Candidate.Kind.HOSTILE, 0, 3);
        src.add("walled", Candidate.Kind.HOSTILE, 0, 4);
        src.add("outOfRange", Candidate.Kind.HOSTILE, 0, 50);
        src.add("cow", Candidate.Kind.PASSIVE, 0, 2);
        src.blocked.add("walled");
        assertEquals(List.of("visible"), tm.find(q(10, 360, TargetSort.DISTANCE, 10), src));
        assertEquals(2, src.losChecks, "raycast only for candidates that passed cheap filters");
        TargetQuery walls = new TargetQuery(10, 360, true, true, false, false, true, true, TargetSort.DISTANCE, 10);
        assertEquals(List.of("visible", "walled"), tm.find(walls, src));
    }

    @Test
    void sortModesWithDistanceTieBreak() {
        Candidate a = src.add("a", Candidate.Kind.HOSTILE, 0, 2);
        Candidate b = src.add("b", Candidate.Kind.HOSTILE, 1, 4);
        Candidate c = src.add("c", Candidate.Kind.HOSTILE, -3, 3);
        a.health = 20; b.health = 5; c.health = 5;
        a.armor = 10; b.armor = 2; c.armor = 15;
        a.hurtTime = 5; b.hurtTime = 0; c.hurtTime = 9;
        assertEquals(List.of("a", "b", "c"), tm.find(q(10, 360, TargetSort.DISTANCE, 10), src));
        assertEquals(List.of("b", "c", "a"), tm.find(q(10, 360, TargetSort.HEALTH, 10), src)); // b,c tie on health; b is nearer
        assertEquals(List.of("b", "a", "c"), tm.find(q(10, 360, TargetSort.ARMOR, 10), src));
        assertEquals(List.of("b", "a", "c"), tm.find(q(10, 360, TargetSort.HURT_TIME, 10), src));
        // Angles to hitbox centers from eye height: b ~17.2 deg, a ~19.8 deg (below the eyes), c ~45.8 deg.
        assertEquals(List.of("b", "a", "c"), tm.find(q(10, 360, TargetSort.ANGLE, 10), src));
    }

    @Test
    void maxTargetsCapsAndEmptyResult() {
        for (int i = 0; i < 5; i++) {
            src.add("m" + i, Candidate.Kind.HOSTILE, 0, 1 + i);
        }
        assertEquals(List.of("m0", "m1"), tm.find(q(10, 360, TargetSort.DISTANCE, 2), src));
        assertEquals("m0", tm.findBest(q(10, 360, TargetSort.DISTANCE, 1), src));
        src.world.clear();
        assertNull(tm.findBest(q(10, 360, TargetSort.DISTANCE, 1), src));
    }

    @Test
    void queryValidation() {
        assertThrows(IllegalArgumentException.class, () -> q(-1, 360, TargetSort.DISTANCE, 1));
        assertThrows(IllegalArgumentException.class, () -> q(3, 0, TargetSort.DISTANCE, 1));
        assertThrows(IllegalArgumentException.class, () -> q(3, 360, TargetSort.DISTANCE, 0));
    }
}
