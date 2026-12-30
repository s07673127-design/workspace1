package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.PredicateArray;
import java.util.List;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the parts of "all of" and "any of" in an array, so that a test needs no iterator. */
@Mixin(targets = "net.minecraft.world.level.levelgen.blockpredicates.CombiningPredicate", remap = false)
abstract class CombiningPredicateMixin implements PredicateArray {
    @Unique private BlockPredicate[] modpackoptimizer$array;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false, require = 1)
    private void modpackoptimizer$keep(List<BlockPredicate> predicates, CallbackInfo info) {
        modpackoptimizer$array = predicates.toArray(new BlockPredicate[0]);
    }

    @Override
    public BlockPredicate[] modpackoptimizer$predicates() {
        return modpackoptimizer$array;
    }
}
