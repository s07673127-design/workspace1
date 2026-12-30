package com.pandaismyname1.ultraterraforged.world.worldgen.terrain;

public interface ITerrain {
    default float erosionModifier() { throw new AssertionError(); }
}
