package com.modpackoptimizer.fix;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block states already read while a disk is being placed in a region of the world under generation. A disk asks for
 * the same few blocks dozens of times, once per rule. Every write through the region drops the written block. A region
 * belongs to one chunk and is worked on by one thread at a time.
 */
public final class StateCache {
    /** Implemented by the region. */
    public interface Holder {
        StateCache modpackoptimizer$cache();
    }

    private static final int SIZE = 16;

    private final long[] keys = new long[SIZE];
    private final BlockState[] states = new BlockState[SIZE];
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private boolean open;

    public void open() {
        open = true;
        Arrays.fill(states, null);
    }

    public void close() {
        open = false;
    }

    /** The cache of a level whose disk is being placed right now, else null. */
    public static StateCache of(Object level) {
        if (level instanceof Holder holder) {
            StateCache cache = holder.modpackoptimizer$cache();
            return cache.open ? cache : null;
        }
        return null;
    }

    /** A position that is only good until the next call. */
    public BlockPos offset(BlockPos pos, Vec3i offset) {
        return at.setWithOffset(pos, offset);
    }

    public BlockState get(WorldGenLevel level, BlockPos pos) {
        long key = pos.asLong();
        int slot = pos.getY() & SIZE - 1;
        BlockState known = states[slot];
        if (known != null && keys[slot] == key) {
            return known;
        }
        BlockState read = level.getBlockState(pos);
        keys[slot] = key;
        states[slot] = read;
        return read;
    }

    public void written(BlockPos pos) {
        states[pos.getY() & SIZE - 1] = null;
    }
}
