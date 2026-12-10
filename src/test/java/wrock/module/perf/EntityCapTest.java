package wrock.module.perf;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EntityCapTest {
    @Test
    void firstMaxAreDrawnRestHidden() {
        int max = 16;
        int drawn = 0;
        for (int before = 0; before < 100; before++) {
            if (!EntityCap.overCap(before, max)) {
                drawn++;
            }
        }
        assertEquals(max, drawn);
    }

    @Test
    void keysDontCollideAcrossTypesAndNearbySections() {
        Set<Long> seen = new HashSet<>();
        for (long section = -50; section < 50; section++) {
            for (int type = 0; type < 200; type++) {
                assertTrue(seen.add(EntityCap.key(section, type)), "collision at " + section + "/" + type);
            }
        }
    }
}
