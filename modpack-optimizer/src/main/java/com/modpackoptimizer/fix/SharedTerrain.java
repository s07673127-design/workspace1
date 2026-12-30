package com.modpackoptimizer.fix;

import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.noise.CellSampler;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.Heightmap;
import com.pandaismyname1.ultraterraforged.world.worldgen.rivermap.Rivermap;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Tile;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * UltraTerraForged makes terrain in tiles that overlap by two chunks on every side, and worked out the overlap anew for
 * each of the two to four tiles it belongs to. Here a chunk of the overlap is kept, as it was before erosion, until the
 * last of its tiles has taken it. The result is the same to the last bit: it depends on the position alone.
 */
public final class SharedTerrain {
    private static final class Entry {
        final Cell[] cells;
        int tilesLeft;

        Entry(Cell[] cells, int tilesLeft) {
            this.cells = cells;
            this.tilesLeft = tilesLeft;
        }
    }

    private final Map<Long, Entry> chunks = new LinkedHashMap<>();
    private final int limit;

    public SharedTerrain(int limit) {
        this.limit = limit;
    }

    public void fill(Tile tile, Heightmap heightmap, int fromX, int fromZ, int toX, int toZ, int tileBits, int border) {
        CellSampler.Provider sampler = heightmap.cellProvider();
        for (int cz = fromZ; cz < toZ; cz++) {
            for (int cx = fromX; cx < toX; cx++) {
                Tile.Chunk chunk = tile.getChunkWriter(cx, cz);
                int blockX = chunk.getBlockX();
                int blockZ = chunk.getBlockZ();
                int tiles = tilesAt(blockX >> 4, tileBits, border) * tilesAt(blockZ >> 4, tileBits, border);
                long key = (long) (blockX >> 4) << 32 | (blockZ >> 4) & 0xFFFFFFFFL;
                if (tiles > 1) {
                    Cell[] known = take(key);
                    if (known != null) {
                        for (int i = 0; i < 256; i++) {
                            copy(known[i], chunk.getCell(i & 15, i >> 4));
                        }
                        continue;
                    }
                }
                Rivermap rivers = null;
                for (int dz = 0; dz < 16; dz++) {
                    for (int dx = 0; dx < 16; dx++) {
                        int x = blockX + dx;
                        int z = blockZ + dz;
                        Cell cell = chunk.getCell(dx, dz);
                        sampler.setCacheCell(cell);
                        heightmap.applyContinent(cell, x, z);
                        rivers = Rivermap.get(cell, rivers, heightmap);
                        heightmap.applyTerrain(cell, x, z, rivers);
                        heightmap.applyClimate(cell, x, z);
                    }
                }
                if (tiles > 1) {
                    Cell[] copy = new Cell[256];
                    for (int i = 0; i < 256; i++) {
                        copy[i] = new Cell();
                        copy(chunk.getCell(i & 15, i >> 4), copy[i]);
                    }
                    keep(key, copy, tiles - 1);
                }
            }
        }
    }

    private static void copy(Cell from, Cell to) {
        to.copyFrom(from);
        to.mountainChainAlpha = from.mountainChainAlpha; // the one field copyFrom leaves out
    }

    /** How many tiles, along one axis, hold a chunk within their borders. */
    public static int tilesAt(int chunk, int tileBits, int border) {
        return (chunk + border >> tileBits) - (chunk - border >> tileBits) + 1;
    }

    private Cell[] take(long key) {
        synchronized (chunks) {
            Entry entry = chunks.get(key);
            if (entry == null) {
                return null;
            }
            if (--entry.tilesLeft <= 0) {
                chunks.remove(key);
            }
            return entry.cells;
        }
    }

    private void keep(long key, Cell[] cells, int tilesLeft) {
        synchronized (chunks) {
            if (chunks.putIfAbsent(key, new Entry(cells, tilesLeft)) == null && chunks.size() > limit) {
                var oldest = chunks.keySet().iterator();
                oldest.next();
                oldest.remove();
            }
        }
    }
}
