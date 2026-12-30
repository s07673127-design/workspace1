package com.modpackoptimizer.fix;

import com.pandaismyname1.ultraterraforged.world.worldgen.noise.NoiseUtil;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.module.Noise;

/**
 * The gullies of one mountain noise. Each cell of its grid (33 to 128 blocks wide) has nine lines, from nine points to
 * their lowest neighbours, which takes 25 looks at the mountain below. They are the same for every column in the cell,
 * yet were worked out for each. For one thread.
 */
public final class ErosionCells {
    private static final int SIZE = 128;

    private final int[] xs = new int[SIZE];
    private final int[] zs = new int[SIZE];
    private final float[] grids = new float[SIZE];
    private final float[][] lines = new float[SIZE][];
    private final float[] heights = new float[25];
    private final boolean[] known = new boolean[25];

    public float value(Noise input, int seed, float x, float z, float grid) {
        int cellX = NoiseUtil.floor(x / grid);
        int cellZ = NoiseUtil.floor(z / grid);
        int slot = (cellX * 31 + cellZ) * 31 + Float.floatToRawIntBits(grid) % 61 & SIZE - 1;
        float[] line = lines[slot];
        if (line == null || xs[slot] != cellX || zs[slot] != cellZ || grids[slot] != grid) {
            if (line == null) {
                line = new float[36];
            }
            lines[slot] = null;
            work(input, seed, cellX, cellZ, grid, line);
            xs[slot] = cellX;
            zs[slot] = cellZ;
            grids[slot] = grid;
            lines[slot] = line;
        }
        float nearest = Float.MAX_VALUE;
        for (int i = 0; i < 36; i += 4) {
            float distance = distance(x, z, line[i], line[i + 1], line[i + 2], line[i + 3]);
            if (distance < nearest) {
                nearest = distance;
            }
        }
        return NoiseUtil.clamp((float) Math.sqrt(nearest) / grid, 0.0F, 1.0F);
    }

    private void work(Noise input, int seed, int cellX, int cellZ, float grid, float[] line) {
        java.util.Arrays.fill(known, false);
        int at = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int ax = cellX + dx;
                int az = cellZ + dz;
                NoiseUtil.Vec2f point = NoiseUtil.cell(seed, ax, az);
                float fromX = (ax + point.x()) * grid;
                float fromZ = (az + point.y()) * grid;
                float toX = fromX;
                float toZ = fromZ;
                float lowest = Float.MAX_VALUE;
                for (int ez = -1; ez <= 1; ez++) {
                    for (int ex = -1; ex <= 1; ex++) {
                        int bx = ax + ex;
                        int bz = az + ez;
                        NoiseUtil.Vec2f other = NoiseUtil.cell(seed, bx, bz);
                        float x = (bx + other.x()) * grid;
                        float z = (bz + other.y()) * grid;
                        int index = (dz + ez + 2) * 5 + dx + ex + 2;
                        if (!known[index]) {
                            heights[index] = input.compute(x, z, 0);
                            known[index] = true;
                        }
                        if (heights[index] < lowest) {
                            lowest = heights[index];
                            toX = x;
                            toZ = z;
                        }
                    }
                }
                line[at++] = fromX;
                line[at++] = fromZ;
                line[at++] = toX;
                line[at++] = toZ;
            }
        }
    }

    private static float distance(float px, float py, float ax, float ay, float bx, float by) {
        float padx = px - ax;
        float pady = py - ay;
        float badx = bx - ax;
        float bady = by - ay;
        float share = NoiseUtil.clamp((padx * badx + pady * bady) / (badx * badx + bady * bady), 0.0F, 1.0F);
        float dx = badx * share - padx;
        float dy = bady * share - pady;
        return dx * dx + dy * dy;
    }
}
