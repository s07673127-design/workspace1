package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.StateCache;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WorldGenRegion.class, remap = false)
abstract class WorldGenRegionMixin implements StateCache.Holder {
    @Unique private final StateCache modpackoptimizer$cache = new StateCache();

    @Override
    public StateCache modpackoptimizer$cache() {
        return modpackoptimizer$cache;
    }

    @Inject(method = {"setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            "m_6933_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z"}, at = @At("RETURN"), remap = false)
    private void modpackoptimizer$written(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> info) {
        modpackoptimizer$cache.written(pos);
    }
}
