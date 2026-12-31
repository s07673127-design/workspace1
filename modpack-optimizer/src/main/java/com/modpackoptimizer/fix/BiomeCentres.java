package com.modpackoptimizer.fix;

/**
 * UltraTerraForged divides the land into areas hundreds of blocks wide, each with one climate: that of its centre.
 * Moisture, temperature, large region and nearness to the sea of the centre are the same for every column in the area,
 * yet were worked out for each. The last ones are kept here, by the exact position. For one thread and one kind.
 */
public final class BiomeCentres {
    private static final int SIZE = 64;

    private final long[] keys = new long[SIZE];
    private final float[] values = new float[SIZE];
    private final boolean[] known = new boolean[SIZE];
    private int slot;

    /** Whether the value is known; if not, it has to be given to {@link #keep}. */
    public boolean find(float x, float z) {
        long key = (long) Float.floatToRawIntBits(x) << 32 | Float.floatToRawIntBits(z) & 0xFFFFFFFFL;
        slot = (int) (key * 0x9E3779B97F4A7C15L >>> 58);
        if (known[slot] && keys[slot] == key) {
            return true;
        }
        keys[slot] = key;
        known[slot] = false;
        return false;
    }

    public float found() {
        return values[slot];
    }

    public float keep(float value) {
        values[slot] = value;
        known[slot] = true;
        return value;
    }

    /** One for each kind of value. */
    public static BiomeCentres[] four() {
        return new BiomeCentres[] {new BiomeCentres(), new BiomeCentres(), new BiomeCentres(), new BiomeCentres()};
    }
}
