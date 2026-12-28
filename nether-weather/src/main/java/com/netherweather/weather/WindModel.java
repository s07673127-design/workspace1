package com.netherweather.weather;

/**
 * Wind as a deterministic function of the shared seed and game time: every client computes the same wind without a
 * single packet. Slow value noise turns the direction, faster noise varies the speed, and gusts arrive in random slots.
 */
public final class WindModel {
    private static final int GUST_SLOT = 160;

    private WindModel() {
    }

    /** Heading in radians. */
    public static float angle(WeatherZone zone, long seed, double time) {
        long key = seed + zone.ordinal() * 7919L;
        float turning = zone.wind().turning();
        return (hash(key, 0) + (noise(key ^ 0x51L, time / 2400.0) - 0.5F) * 1.6F) * 6.2831855F
                + (noise(key ^ 0x52L, time / (420.0 / turning)) - 0.5F) * turning;
    }

    /** Speed in blocks per tick, gusts included. */
    public static float speed(WeatherZone zone, long seed, double time, float intensity) {
        long key = seed + zone.ordinal() * 7919L;
        WeatherZone.Wind wind = zone.wind();
        float mean = wind.calm() + (wind.storm() - wind.calm()) * intensity * intensity;
        return mean * (0.65F + 0.7F * noise(key ^ 0x53L, time / 90.0)) + wind.gust() * gust(zone, seed, time, intensity);
    }

    /** Strength of the current gust, 0..1. Gusts are rare and weak in light weather, frequent and strong in storms. */
    public static float gust(WeatherZone zone, long seed, double time, float intensity) {
        long key = seed + zone.ordinal() * 7919L;
        long slot = (long) Math.floor(time / GUST_SLOT);
        if (hash(key ^ 0x54L, slot) > 0.12F + 0.68F * intensity) {
            return 0.0F;
        }
        float length = 55.0F + 75.0F * hash(key ^ 0x55L, slot);
        float begin = (GUST_SLOT - length) * hash(key ^ 0x56L, slot);
        float t = ((float) (time - slot * (double) GUST_SLOT) - begin) / length;
        if (t <= 0.0F || t >= 1.0F) {
            return 0.0F;
        }
        // Rises quickly, dies down slowly.
        float shape = t < 0.25F ? smooth(t / 0.25F) : smooth(1.0F - (t - 0.25F) / 0.75F);
        return shape * (0.5F + 0.5F * hash(key ^ 0x57L, slot)) * (0.25F + 0.75F * intensity);
    }

    /** Smooth 1D value noise, 0..1. */
    public static float noise(long key, double position) {
        long cell = (long) Math.floor(position);
        float a = hash(key, cell);
        return a + (hash(key, cell + 1) - a) * smooth((float) (position - cell));
    }

    /** Uniform pseudo random value in [0, 1). */
    public static float hash(long key, long index) {
        long value = key * 0x9E3779B97F4A7C15L + index * 0xC2B2AE3D27D4EB4FL;
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return ((value ^ value >>> 31) >>> 40) * 0x1.0p-24F;
    }

    private static float smooth(float t) {
        return t * t * (3.0F - 2.0F * t);
    }
}
