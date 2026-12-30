package com.livingvillages.village;

import net.minecraft.world.level.block.state.BlockState;

/** A block a village lost and wants back. */
public record Damage(BlockState state, Kind kind, long time) {
    public enum Kind {
        /** Earth, sand, stone: filled by road workers. */
        GROUND,
        /** Path surfaces: repaired by road workers. */
        ROAD,
        /** Fences, walls and houses: repaired by builders. */
        STRUCTURE
    }
}
