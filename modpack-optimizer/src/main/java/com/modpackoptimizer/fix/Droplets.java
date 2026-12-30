package com.modpackoptimizer.fix;

import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.NoiseUtil;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Size;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Tile;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.filter.Modifier;
import com.pandaismyname1.ultraterraforged.world.worldgen.util.FastRandom;

/**
 * UltraTerraForged's rain: thousands of drops run down each tile and wear it away. The same drops in the same order,
 * with the same sums, but over arrays of numbers instead of 37 000 cell objects spread over memory.
 */
public final class Droplets {
    public record Rules(float erode, float deposit, float speed, float water, int life, int seed, Modifier modifier,
            int[][] brushCells, float[][] brushWeights) {}

    /** Radius of the brush a drop wears the ground with. */
    private static final int RADIUS = 4;
    private static final ThreadLocal<Droplets> LOCAL = ThreadLocal.withInitial(Droplets::new);

    private float[] height = {};
    /** How strongly a cell is worn, negative infinity where not at all. */
    private float[] strength = {};
    /** Four for each cell: erosion, erosion count, sediment, sediment count. */
    private float[] log = {};

    public static void run(Tile tile, int perChunk, Rules rules) {
        LOCAL.get().rain(tile, perChunk, rules);
    }

    private void rain(Tile tile, int perChunk, Rules rules) {
        Size size = tile.getBlockSize();
        int width = size.total();
        Cell[] cells = tile.getBacking();
        read(cells, width * width);
        int middle = width / 2 * width + width / 2;
        int[] brush = rules.brushCells[middle].clone();
        for (int i = 0; i < brush.length; i++) {
            brush[i] -= middle;
        }
        int chunkX = (tile.getBlockX() >> 4) - (size.border() >> 4);
        int chunkZ = (tile.getBlockZ() >> 4) - (size.border() >> 4);
        int chunks = width >> 4;
        FastRandom random = new FastRandom();
        for (int i = 0; i < perChunk; i++) {
            long round = NoiseUtil.seed(rules.seed, i);
            for (int cz = 0; cz < chunks; cz++) {
                for (int cx = 0; cx < chunks; cx++) {
                    random.seed(NoiseUtil.seed(chunkX + cx, chunkZ + cz), round);
                    float x = (cx << 4) + random.nextInt(16);
                    float z = (cz << 4) + random.nextInt(16);
                    drop(NoiseUtil.clamp(x, 1.0F, width - 2), NoiseUtil.clamp(z, 1.0F, width - 2), width, rules, brush, rules.brushWeights[middle]);
                }
            }
        }
        write(cells, width * width);
    }

    private void read(Cell[] cells, int count) {
        if (height.length < count) {
            height = new float[count];
            strength = new float[count];
            log = new float[count * 4];
        }
        for (int i = 0; i < count; i++) {
            Cell cell = cells[i];
            height[i] = cell.height;
            log[i * 4] = cell.localErosion;
            log[i * 4 + 1] = cell.localErosion2;
            log[i * 4 + 2] = cell.sediment;
            log[i * 4 + 3] = cell.sediment2;
            strength[i] = cell.erosionMask ? Float.NEGATIVE_INFINITY : strength(cell);
        }
    }

    private static float strength(Cell cell) {
        float strength = 1.0F;
        float terrain = cell.terrain.erosionModifier();
        if (terrain != 1.0F) {
            strength = NoiseUtil.lerp(1.0F, terrain, NoiseUtil.map(cell.terrainRegionEdge, 0.0F, 0.15F, 0.15F));
        }
        if (cell.riverDistance < 0.1F) {
            strength *= NoiseUtil.map(cell.riverDistance, 0.002F, 0.1F, 0.098F);
        }
        return strength;
    }

    private void write(Cell[] cells, int count) {
        for (int i = 0; i < count; i++) {
            Cell cell = cells[i];
            cell.height = height[i];
            cell.localErosion = log[i * 4];
            cell.localErosion2 = log[i * 4 + 1];
            cell.sediment = log[i * 4 + 2];
            cell.sediment2 = log[i * 4 + 3];
        }
    }

    private void drop(float x, float z, int width, Rules rules, int[] innerBrush, float[] innerWeights) {
        float[] height = this.height;
        float dirX = 0.0F;
        float dirZ = 0.0F;
        float sediment = 0.0F;
        float speed = rules.speed;
        float water = rules.water;
        for (int life = 0; life < rules.life; life++) {
            int cellX = (int) x;
            int cellZ = (int) z;
            int at = cellZ * width + cellX;
            float inX = x - cellX;
            float inZ = z - cellZ;
            float nw = height[at];
            float ne = height[at + 1];
            float sw = height[at + width];
            float se = height[at + width + 1];
            float slopeX = (ne - nw) * (1.0F - inZ) + (se - sw) * inZ;
            float slopeZ = (sw - nw) * (1.0F - inX) + (se - ne) * inX;
            float here = nw * (1.0F - inX) * (1.0F - inZ) + ne * inX * (1.0F - inZ) + sw * (1.0F - inX) * inZ + se * inX * inZ;
            dirX = dirX * 0.05F - slopeX * 0.95F;
            dirZ = dirZ * 0.05F - slopeZ * 0.95F;
            float length = (float) Math.sqrt(dirX * dirX + dirZ * dirZ);
            if (Float.isNaN(length)) {
                length = 0.0F;
            }
            if (length != 0.0F) {
                dirX /= length;
                dirZ /= length;
            }
            x += dirX;
            z += dirZ;
            if (dirX == 0.0F && dirZ == 0.0F || x < 0.0F || x >= width - 1 || z < 0.0F || z >= width - 1) {
                return;
            }
            float change = heightAt(height, width, x, z) - here;
            float capacity = Math.max(-change * speed * water * 4.0F, 0.01F);
            if (sediment > capacity || change > 0.0F) {
                float amount = change > 0.0F ? Math.min(change, sediment) : (sediment - capacity) * rules.deposit;
                sediment -= amount;
                deposit(at, amount * (1.0F - inX) * (1.0F - inZ), rules.modifier);
                deposit(at + 1, amount * inX * (1.0F - inZ), rules.modifier);
                deposit(at + width, amount * (1.0F - inX) * inZ, rules.modifier);
                deposit(at + width + 1, amount * inX * inZ, rules.modifier);
            } else {
                float amount = Math.min((capacity - sediment) * rules.erode, -change);
                boolean inner = cellZ > RADIUS && cellZ < width - RADIUS && cellX > RADIUS + 1 && cellX < width - RADIUS;
                sediment = inner ? erode(at, innerBrush, innerWeights, amount, sediment, rules.modifier)
                        : erode(0, rules.brushCells[at], rules.brushWeights[at], amount, sediment, rules.modifier);
            }
            speed = (float) Math.sqrt(speed * speed + change * 3.0F);
            water *= 0.99F;
            if (Float.isNaN(speed)) {
                speed = 0.0F;
            }
        }
    }

    private static float heightAt(float[] height, int width, float x, float z) {
        int cellX = (int) x;
        int cellZ = (int) z;
        float inX = x - cellX;
        float inZ = z - cellZ;
        int at = cellZ * width + cellX;
        return height[at] * (1.0F - inX) * (1.0F - inZ) + height[at + 1] * inX * (1.0F - inZ)
                + height[at + width] * (1.0F - inX) * inZ + height[at + width + 1] * inX * inZ;
    }

    private float erode(int base, int[] brush, float[] weights, float amount, float sediment, Modifier modifier) {
        float[] height = this.height;
        float[] strength = this.strength;
        float[] log = this.log;
        for (int i = 0; i < brush.length; i++) {
            int at = base + brush[i];
            float old = height[at];
            float taken = Math.min(old, amount * weights[i]);
            float force = strength[at];
            if (force != Float.NEGATIVE_INFINITY) {
                float change = modifier.getValueModifier(old) * force * taken;
                height[at] = old - change;
                log[at * 4] -= change;
                log[at * 4 + 1] += 0.005F;
            }
            sediment += taken;
        }
        return sediment;
    }

    private void deposit(int at, float amount, Modifier modifier) {
        float force = strength[at];
        if (force != Float.NEGATIVE_INFINITY) {
            float change = modifier.getValueModifier(height[at]) * force * amount;
            height[at] += change;
            log[at * 4 + 2] += change;
            log[at * 4 + 3] += 0.1F;
        }
    }
}
