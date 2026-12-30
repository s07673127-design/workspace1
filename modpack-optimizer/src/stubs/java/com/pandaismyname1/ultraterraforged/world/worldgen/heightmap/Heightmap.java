package com.pandaismyname1.ultraterraforged.world.worldgen.heightmap;

import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.noise.CellSampler;
import com.pandaismyname1.ultraterraforged.world.worldgen.rivermap.Rivermap;

public final class Heightmap {
    public CellSampler.Provider cellProvider() { throw new AssertionError(); }
    public void applyContinent(Cell cell, float x, float z) { throw new AssertionError(); }
    public void applyTerrain(Cell cell, float x, float z, Rivermap rivers) { throw new AssertionError(); }
    public void applyClimate(Cell cell, float x, float z) { throw new AssertionError(); }
}
