package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.PredicateArray;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(targets = "net.minecraft.world.level.levelgen.blockpredicates.AllOfPredicate", remap = false)
abstract class AllOfPredicateMixin {
    /**
     * @author Modpack Optimizer
     * @reason Same tests in the same order, without creating an iterator for every block.
     */
    @Overwrite(remap = false)
    public boolean test(WorldGenLevel level, BlockPos pos) {
        for (BlockPredicate predicate : ((PredicateArray) this).modpackoptimizer$predicates()) {
            if (!predicate.test(level, pos)) {
                return false;
            }
        }
        return true;
    }
}
