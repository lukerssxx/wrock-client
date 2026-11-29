package wrock.scan;

/**
 * Packs block positions into a long with the same layout as {@code BlockPos.asLong}
 * (x: 26 bits, z: 26 bits, y: 12 bits), without touching Minecraft classes, so scan results
 * stay compact (8 bytes per block) and testable.
 */
public final class Pos {
    private static final int XZ_BITS = 26;
    private static final int Y_BITS = 12;
    private static final long X_MASK = (1L << XZ_BITS) - 1;
    private static final long Y_MASK = (1L << Y_BITS) - 1;
    private static final long Z_MASK = (1L << XZ_BITS) - 1;
    private static final int Z_SHIFT = Y_BITS;
    private static final int X_SHIFT = Y_BITS + XZ_BITS;

    private Pos() {
    }

    public static long pack(int x, int y, int z) {
        return ((long) x & X_MASK) << X_SHIFT | ((long) y & Y_MASK) | ((long) z & Z_MASK) << Z_SHIFT;
    }

    public static int x(long p) {
        return (int) (p << (64 - X_SHIFT - XZ_BITS) >> (64 - XZ_BITS));
    }

    public static int y(long p) {
        return (int) (p << (64 - Y_BITS) >> (64 - Y_BITS));
    }

    public static int z(long p) {
        return (int) (p << (64 - Z_SHIFT - XZ_BITS) >> (64 - XZ_BITS));
    }
}
