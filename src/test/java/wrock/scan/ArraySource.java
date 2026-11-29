package wrock.scan;

import java.util.function.Predicate;

/** Synthetic chunk snapshot over String "block states" for tests. */
public final class ArraySource implements BlockSource<String> {
    private final int cx, cz, minY;
    private final String[][] sections; // [section][y*256 + z*16 + x], null = absent

    public ArraySource(int cx, int cz, int minY, int sectionCount) {
        this.cx = cx;
        this.cz = cz;
        this.minY = minY;
        this.sections = new String[sectionCount][];
    }

    /** Sets a block at local x/z and world y; creates the section (filled with "air") on demand. */
    public ArraySource set(int x, int y, int z, String state) {
        int s = (y - minY) >> 4;
        if (sections[s] == null) {
            sections[s] = new String[4096];
            java.util.Arrays.fill(sections[s], "air");
        }
        sections[s][((y - minY) & 15) * 256 + z * 16 + x] = state;
        return this;
    }

    public int reads;

    @Override public int chunkX() { return cx; }
    @Override public int chunkZ() { return cz; }
    @Override public int minY() { return minY; }
    @Override public int sectionCount() { return sections.length; }
    @Override public boolean hasSection(int i) { return sections[i] != null; }

    @Override
    public boolean sectionMaybeHas(int i, Predicate<String> p) {
        if (sections[i] == null) {
            return false;
        }
        for (String s : sections[i]) {
            if (p.test(s)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String get(int i, int x, int y, int z) {
        reads++;
        return sections[i][y * 256 + z * 16 + x];
    }
}
