package com.pandaismyname1.ultraterraforged.world.worldgen.cell;

import com.pandaismyname1.ultraterraforged.world.worldgen.terrain.Terrain;

public class Cell {
    public float height;
    public float localErosion;
    public float localErosion2;
    public float sediment;
    public float sediment2;
    public float terrainRegionEdge;
    public float riverDistance;
    public float mountainChainAlpha;
    public boolean erosionMask;
    public Terrain terrain;

    public Cell reset() { throw new AssertionError(); }
    public void copyFrom(Cell other) { throw new AssertionError(); }
}
