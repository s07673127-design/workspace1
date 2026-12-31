package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.StreamReads;
import com.pandaismyname1.ultraterraforged.world.worldgen.WorldGenFlags;
import java.util.OptionalInt;
import java.util.function.Predicate;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Streams Reflowing reads the height of the land in thousands of places far around to plan its streams. In a world of
 * UltraTerraForged each such read made a whole tile of 192 x 192 columns, eroded and smoothed. UltraTerraForged has a
 * quick way for reads that only look, one or two blocks off at most places; it is used here for those reads.
 */
@Mixin(value = NoiseBasedChunkGenerator.class, remap = false)
abstract class StreamReadsMixin {
    @Redirect(method = {"m_214096_", "m_214184_"}, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/levelgen/NoiseBasedChunkGenerator;m_224239_(Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;IILorg/apache/commons/lang3/mutable/MutableObject;Ljava/util/function/Predicate;)Ljava/util/OptionalInt;"))
    private OptionalInt modpackoptimizer$look(NoiseBasedChunkGenerator self, LevelHeightAccessor level, RandomState random, int x, int z,
            MutableObject<NoiseColumn> column, Predicate<BlockState> stop) {
        if (!StreamReads.asking()) {
            return self.iterateNoiseColumn(level, random, x, z, column, stop);
        }
        WorldGenFlags.enterApproximate();
        try {
            return column == null ? StreamReads.height(self, level, random, x, z, stop)
                    : self.iterateNoiseColumn(level, random, x, z, column, stop);
        } finally {
            WorldGenFlags.leaveApproximate();
        }
    }
}
