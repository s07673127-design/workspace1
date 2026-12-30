package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.StateAnswers;
import com.modpackoptimizer.fix.StateCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.blockpredicates.StateTestingPredicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A rule about one block. Each redirect is listed under the name used in the installed game and, where it matters for
 * tests, under the development name.
 */
@Mixin(value = StateTestingPredicate.class, remap = false)
abstract class StateTestingPredicateMixin {
    @Unique private static final String TEST = "test(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;)Z";
    @Unique private final StateAnswers modpackoptimizer$answers = new StateAnswers();

    @Redirect(method = TEST, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/core/BlockPos;m_121955_(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/core/BlockPos;"))
    private BlockPos modpackoptimizer$offset(BlockPos pos, Vec3i offset, WorldGenLevel level, BlockPos same) {
        if (offset == Vec3i.ZERO) {
            return pos;
        }
        StateCache cache = StateCache.of(level);
        return cache == null ? pos.offset(offset) : cache.offset(pos, offset);
    }

    @Redirect(method = TEST, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/WorldGenLevel;m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState modpackoptimizer$read(WorldGenLevel level, BlockPos pos) {
        StateCache cache = StateCache.of(level);
        return cache == null ? level.getBlockState(pos) : cache.get(level, pos);
    }

    @Redirect(method = TEST, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/levelgen/blockpredicates/StateTestingPredicate;m_183454_(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean modpackoptimizer$answer(StateTestingPredicate self, BlockState state) {
        return modpackoptimizer$ask(self, state);
    }

    @Redirect(method = TEST, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/levelgen/blockpredicates/StateTestingPredicate;test(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean modpackoptimizer$answerDev(StateTestingPredicate self, BlockState state) {
        return modpackoptimizer$ask(self, state);
    }

    @Unique
    private boolean modpackoptimizer$ask(StateTestingPredicate self, BlockState state) {
        StateAnswers.Answer known = modpackoptimizer$answers.find(state);
        if (known != null) {
            return known.value();
        }
        int age = StateAnswers.age();
        boolean value = self.test(state);
        modpackoptimizer$answers.put(state, value, age);
        return value;
    }
}
