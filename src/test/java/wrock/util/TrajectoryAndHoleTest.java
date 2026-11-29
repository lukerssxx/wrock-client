package wrock.util;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TrajectoryAndHoleTest {
    @Test
    void velocityFromRotation() {
        double[] v = TrajectorySim.velocity(0, 0, 0, 3);
        assertEquals(0, v[0], 1e-9);
        assertEquals(0, v[1], 1e-9);
        assertEquals(3, v[2], 1e-9); // yaw 0 faces +Z
        v = TrajectorySim.velocity(90, 0, 0, 1);
        assertEquals(-1, v[0], 1e-9); // yaw 90 faces -X
        v = TrajectorySim.velocity(0, -90, 0, 1);
        assertEquals(1, v[1], 1e-6); // looking straight up
    }

    @Test
    void arrowOnFlatGroundLandsAtVanillaRange() {
        // Full-power bow (3.0) at 45 degrees from y=0 onto y=0: vanilla arrows travel roughly 100+ blocks.
        double[] v = TrajectorySim.velocity(0, -45, 0, 3.0);
        TrajectorySim.Path p = TrajectorySim.simulate(0, 0, 0, v[0], v[1], v[2], 0.05, 0.99, true, -100,
                (x1, y1, z1, x2, y2, z2) -> y2 < 0 && y1 >= 0 ? y1 / (y1 - y2) : -1, new TrajectorySim.Path(500));
        assertTrue(p.hit);
        double range = p.points[(p.count - 1) * 3 + 2];
        assertTrue(range > 80 && range < 140, "range " + range);
    }

    @Test
    void tickOrderDiffers() {
        TrajectorySim.HitTest none = (a, b, c, d, e, f) -> -1;
        TrajectorySim.Path arrow = TrajectorySim.simulate(0, 0, 0, 1, 0, 0, 0.05, 0.99, true, -1000, none, new TrajectorySim.Path(3));
        TrajectorySim.Path throwable = TrajectorySim.simulate(0, 0, 0, 1, 0, 0, 0.05, 0.99, false, -1000, none, new TrajectorySim.Path(3));
        assertEquals(0.0, arrow.points[4], 1e-12, "arrow: first step moves before gravity");
        assertEquals(-0.0495, throwable.points[4], 1e-9, "throwable: gravity and drag first");
    }

    @Test
    void stopsBelowMinY() {
        TrajectorySim.Path p = TrajectorySim.simulate(0, 0, 0, 0, -10, 0, 0.05, 0.99, true, -25, (a, b, c, d, e, f) -> -1,
                new TrajectorySim.Path(100));
        assertFalse(p.hit);
        assertTrue(p.count < 10);
    }

    @Test
    void holes() {
        Map<String, Integer> blocks = new HashMap<>();
        HoleScan.Lookup l = (x, y, z) -> blocks.getOrDefault(x + "," + y + "," + z, HoleScan.AIR);
        // Bedrock hole at (0, 1, 0): floor and four sides.
        for (int[] d : new int[][] {{0, 0, 0}, {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}}) {
            blocks.put(d[0] + "," + d[1] + "," + d[2], HoleScan.BEDROCK);
        }
        assertEquals(HoleScan.Type.BEDROCK, HoleScan.check(l, 0, 1, 0));
        blocks.put("1,1,0", HoleScan.RESISTANT);
        assertEquals(HoleScan.Type.SAFE, HoleScan.check(l, 0, 1, 0));
        blocks.put("1,1,0", HoleScan.OTHER);
        assertNull(HoleScan.check(l, 0, 1, 0), "dirt wall: not safe");
        blocks.put("1,1,0", HoleScan.BEDROCK);
        blocks.put("0,2,0", HoleScan.OTHER);
        assertNull(HoleScan.check(l, 0, 1, 0), "no headroom");
        blocks.remove("0,2,0");
        List<HoleScan.Hole> found = HoleScan.scan(l, 0, 1, 0, 3, 2);
        assertEquals(1, found.size());
        assertEquals(new HoleScan.Hole(0, 1, 0, HoleScan.Type.BEDROCK), found.get(0));
    }
}
