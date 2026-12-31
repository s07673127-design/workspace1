package com.modpackoptimizer.fix;

import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Thin Air looks at every block of each loaded chunk, up to 98304 in one tick, for the few that change the air.
 * Each part of a chunk keeps a list of the kinds of blocks in it, so parts without such a block are left out.
 */
public final class AirScan {
    public static <T> void collect(LevelChunk chunk, Map<BlockPos, T> into, Function<BlockState, T> quality) {
        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(state -> quality.apply(state) != null)) {
                continue;
            }
            int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    int top = Math.min(16, chunk.getLevel().getHeight(Heightmap.Types.WORLD_SURFACE, minX + x, minZ + z) - bottom);
                    for (int y = 0; y < top; y++) {
                        T found = quality.apply(section.getBlockState(x, y, z));
                        if (found != null) {
                            into.put(new BlockPos(minX + x, bottom + y, minZ + z), found);
                        }
                    }
                }
            }
        }
    }

    private AirScan() {}
}
