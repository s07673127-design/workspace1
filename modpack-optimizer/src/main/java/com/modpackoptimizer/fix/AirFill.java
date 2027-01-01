package com.modpackoptimizer.fix;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import toughasnails.temperature.AreaFill.FillPos;
import toughasnails.temperature.AreaFill.PositionChecker;

/**
 * Spreads through air from one block to all others within reach. Tough As Nails counts the same block as new for every
 * depth and every side it is entered from; here a block is expanded once, at its least depth, which reaches the same blocks.
 */
public final class AirFill {
    private static final Direction[] SIDES = Direction.values();

    public static void fill(Level level, BlockPos start, PositionChecker checker, int reach) {
        LongOpenHashSet open = new LongOpenHashSet();
        LongOpenHashSet[] tested = {new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()};
        ArrayDeque<FillPos> queue = new ArrayDeque<>();
        visit(level, new FillPos(start.immutable(), 1, Direction.DOWN), checker, open, tested, queue);
        FillPos next;
        while ((next = queue.poll()) != null) {
            if (next.depth() >= reach) {
                continue;
            }
            for (Direction side : SIDES) {
                visit(level, new FillPos(next.pos().relative(side), next.depth() + 1, side.getOpposite()), checker, open, tested, queue);
            }
        }
    }

    private static void visit(Level level, FillPos at, PositionChecker checker, LongOpenHashSet open, LongOpenHashSet[] tested, ArrayDeque<FillPos> queue) {
        long key = at.pos().asLong();
        // Whether air passes depends on the axis it comes along, so a block is tested once per axis. A block that lets
        // air through one way may still be a wall the other way.
        if (!tested[at.source().getAxis().ordinal()].add(key)) {
            return;
        }
        // A chunk that is not finished yet is a wall: reading it would stop the server until it has been generated.
        // Level.hasChunk also says yes to a chunk that is only planned.
        if (level.getChunkSource().getChunkNow(at.pos().getX() >> 4, at.pos().getZ() >> 4) == null) {
            return;
        }
        if (checker.isPassable(level, at)) {
            if (open.add(key)) {
                checker.onPassable(level, at);
                queue.add(at);
            }
        } else {
            checker.onSolid(level, at);
        }
    }

    private AirFill() {}
}
