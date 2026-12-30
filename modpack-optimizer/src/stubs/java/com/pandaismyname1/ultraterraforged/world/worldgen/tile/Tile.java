package com.pandaismyname1.ultraterraforged.world.worldgen.tile;

import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;

public class Tile {
    public int getBlockX() { throw new AssertionError(); }
    public int getBlockZ() { throw new AssertionError(); }
    public Size getBlockSize() { throw new AssertionError(); }
    public Cell[] getBacking() { throw new AssertionError(); }
    public Chunk getChunkWriter(int chunkX, int chunkZ) { throw new AssertionError(); }

    public class Chunk {
        public int getBlockX() { throw new AssertionError(); }
        public int getBlockZ() { throw new AssertionError(); }
        public Cell getCell(int blockX, int blockZ) { throw new AssertionError(); }
    }
}
