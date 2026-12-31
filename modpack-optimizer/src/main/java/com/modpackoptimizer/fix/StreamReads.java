package com.modpackoptimizer.fix;

import com.pandaismyname1.ultraterraforged.world.worldgen.GeneratorContext;
import com.pandaismyname1.ultraterraforged.world.worldgen.UTFRandomState;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.WorldLookup;
import java.lang.ref.WeakReference;
import java.util.OptionalInt;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Reads of far land by Streams Reflowing and by the campaign map of Hundred Years War in a world of UltraTerraForged. */
public final class StreamReads {
    private static final StackWalker WALKER = StackWalker.getInstance();
    private static final String CAMPAIGN_MAP = "ydmsama.hundred_years_war.main.army.map.MacroMapSampler";
    private static final int ABOVE = 24;
    private static final ThreadLocal<Boolean> LOOKING = ThreadLocal.withInitial(() -> {
        String name = Thread.currentThread().getName();
        return name.startsWith("streamsreflowing-") || name.startsWith("HYW-macro-map-gen");
    });
    private static final ThreadLocal<Cells> CELLS = ThreadLocal.withInitial(Cells::new);

    private StreamReads() {}

    private static boolean onlyLooks(String caller) {
        return caller.startsWith("dev.streamsreflowing.") || caller.startsWith(CAMPAIGN_MAP);
    }

    /** Threads that plan streams or draw the campaign map: they never make a chunk, so all they read of the land is a look. */
    public static boolean lookingThread() {
        return LOOKING.get();
    }

    /** The caller stands directly above the game's method; mixins may put a frame or two in between. */
    public static boolean asking() {
        return WALKER.walk((Stream<StackWalker.StackFrame> frames) ->
                frames.skip(2).limit(4).anyMatch(frame -> onlyLooks(frame.getClassName())));
    }

    /** Whether one of them asks the world's biome source for a biome, some twenty frames up. */
    public static boolean askingForBiome() {
        return WALKER.walk((Stream<StackWalker.StackFrame> frames) -> {
            boolean source = false;
            for (var all = frames.skip(3).limit(40).iterator(); all.hasNext(); ) {
                String name = all.next().getClassName();
                if (name.equals("net.minecraft.world.level.biome.MultiNoiseBiomeSource")) {
                    source = true;
                } else if (source) {
                    return onlyLooks(name);
                }
            }
            return false;
        });
    }

    /**
     * The game works out the noise of a whole column of the world to find its topmost block. UltraTerraForged knows
     * where the ground is, so the empty air high above it is left out; if the ground turns out to reach higher, all is worked out.
     * To be called while UltraTerraForged answers approximately.
     */
    public static OptionalInt height(NoiseBasedChunkGenerator generator, LevelHeightAccessor level, RandomState random, int x, int z,
            Predicate<BlockState> stop) {
        GeneratorContext context = (Object) random instanceof UTFRandomState state ? state.generatorContext() : null;
        if (context != null) {
            Cell cell = new Cell();
            context.lookup.applyAsGenerated(cell.reset(), x >> 2 << 2, z >> 2 << 2);
            int ground = context.levels.scale(cell.height);
            int bottom = level.getMinBuildHeight(); // the game finds the levels of underground water from here
            int top = Math.min(level.getMaxBuildHeight(), (Math.max(ground, generator.getSeaLevel()) + ABOVE >> 4) + 1 << 4);
            if (top > bottom && top < level.getMaxBuildHeight()) {
                OptionalInt found = generator.iterateNoiseColumn(LevelHeightAccessor.create(bottom, top - bottom), random, x, z, null, stop);
                if (found.isPresent() && found.getAsInt() < top) {
                    return found;
                }
            }
        }
        return generator.iterateNoiseColumn(level, random, x, z, null, stop);
    }

    /** Neighbouring reads need the same corners. Cells that were worked out lately on this thread are kept. */
    public static void cell(WorldLookup lookup, Cell cell, int x, int z) {
        Cells cells = CELLS.get();
        if (cells.lookup.get() != lookup) {
            cells.lookup = new WeakReference<>(lookup);
            java.util.Arrays.fill(cells.known, false);
        }
        int slot = (x >> 2 & 63) << 6 | z >> 2 & 63;
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        if (cells.known[slot] && cells.keys[slot] == key) {
            SharedTerrain.copy(cells.cells[slot], cell);
            return;
        }
        lookup.compute(cell, x, z);
        if (cells.cells[slot] == null) {
            cells.cells[slot] = new Cell();
        }
        SharedTerrain.copy(cell, cells.cells[slot]);
        cells.keys[slot] = key;
        cells.known[slot] = true;
    }

    private static final class Cells {
        WeakReference<WorldLookup> lookup = new WeakReference<>(null);
        final Cell[] cells = new Cell[4096];
        final long[] keys = new long[4096];
        final boolean[] known = new boolean[4096];
    }
}
