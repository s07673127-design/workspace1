package com.netherweather.client;

import com.netherweather.weather.WeatherZone;
import com.netherweather.weather.WeatherZones;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * Coarse map of the weather zones around the camera. It makes weather local: storms in a neighbouring biome are drawn
 * where they are, and biome borders blend over some 20 blocks. Biomes are looked up only when the camera has moved.
 */
public final class ZoneMap {
    public static final int SIZE = 32;
    public static final int CELL = 8;
    private static final int REFRESH_TICKS = 60;
    private static final byte UNKNOWN = -1;

    private final byte[] zones = new byte[SIZE * SIZE];
    /** Blurred share of each zone per cell. */
    private float[] weights = new float[SIZE * SIZE * WeatherZone.COUNT];
    private float[] scratch = new float[SIZE * SIZE * WeatherZone.COUNT];
    private final BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
    private int originX;
    private int originZ;
    private int age = REFRESH_TICKS;

    public void invalidate() {
        age = REFRESH_TICKS;
    }

    public void update(ClientLevel level, Vec3 camera) {
        int x = Mth.floorDiv(Mth.floor(camera.x), CELL) - SIZE / 2;
        int z = Mth.floorDiv(Mth.floor(camera.z), CELL) - SIZE / 2;
        if (++age < REFRESH_TICKS && x == originX && z == originZ) {
            return;
        }
        age = 0;
        originX = x;
        originZ = z;
        int y = Mth.clamp(Mth.floor(camera.y), 8, 120);
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                position.set((x + column) * CELL + CELL / 2, y, (z + row) * CELL + CELL / 2);
                WeatherZone zone = WeatherZones.of(level.getBiome(position));
                zones[row * SIZE + column] = zone == null ? UNKNOWN : (byte) zone.ordinal();
            }
        }
        computeWeights();
    }

    private void computeWeights() {
        Arrays.fill(weights, 0.0F);
        for (int i = 0; i < zones.length; i++) {
            if (zones[i] != UNKNOWN) {
                weights[i * WeatherZone.COUNT + zones[i]] = 1.0F;
            }
        }
        blur(1);
        blur(SIZE);
        for (int i = 0; i < zones.length; i++) {
            float sum = 0.0F;
            for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
                sum += weights[i * WeatherZone.COUNT + zone];
            }
            // Next to missing chunks the known neighbours are scaled up; far away from any, the cell stays empty.
            if (sum > 0.05F) {
                for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
                    weights[i * WeatherZone.COUNT + zone] /= sum;
                }
            }
        }
    }

    private void blur(int stride) {
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                int cell = row * SIZE + column;
                int along = stride == 1 ? column : row;
                int before = along > 0 ? cell - stride : cell;
                int after = along < SIZE - 1 ? cell + stride : cell;
                for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
                    scratch[cell * WeatherZone.COUNT + zone] = 0.25F * weights[before * WeatherZone.COUNT + zone]
                            + 0.5F * weights[cell * WeatherZone.COUNT + zone]
                            + 0.25F * weights[after * WeatherZone.COUNT + zone];
                }
            }
        }
        float[] swap = weights;
        weights = scratch;
        scratch = swap;
    }

    /** Zone index at a world position, or -1 outside the known area. */
    public int zoneAt(double x, double z) {
        int column = Mth.floorDiv(Mth.floor(x), CELL) - originX;
        int row = Mth.floorDiv(Mth.floor(z), CELL) - originZ;
        return column < 0 || row < 0 || column >= SIZE || row >= SIZE ? UNKNOWN : zones[row * SIZE + column];
    }

    /** Share of a zone in a cell of the map, 0..1. */
    public float weight(int cell, int zone) {
        return weights[cell * WeatherZone.COUNT + zone];
    }

    /** Bilinear share of every zone at a world position. */
    public void sample(double x, double z, float[] result) {
        float u = (float) Mth.clamp(x / CELL - originX - 0.5, 0.0, SIZE - 1.001);
        float v = (float) Mth.clamp(z / CELL - originZ - 0.5, 0.0, SIZE - 1.001);
        int cell = (int) v * SIZE + (int) u;
        float fu = Mth.frac(u);
        float fv = Mth.frac(v);
        for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
            result[zone] = Mth.lerp(fv, Mth.lerp(fu, weight(cell, zone), weight(cell + 1, zone)),
                    Mth.lerp(fu, weight(cell + SIZE, zone), weight(cell + SIZE + 1, zone)));
        }
    }

    public double worldX() {
        return (double) originX * CELL;
    }

    public double worldZ() {
        return (double) originZ * CELL;
    }
}
