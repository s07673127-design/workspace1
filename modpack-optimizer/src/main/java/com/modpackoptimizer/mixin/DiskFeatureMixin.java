package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.StateCache;
import net.minecraft.world.level.levelgen.feature.DiskFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DiskFeature.class, remap = false)
abstract class DiskFeatureMixin {
    @Inject(method = {"place(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z",
            "m_142674_(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z"}, at = @At("HEAD"), remap = false)
    private void modpackoptimizer$open(FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> info) {
        // Only the region of a chunk being generated reports its writes; a bone meal disk in the live world does not.
        if (context.level() instanceof StateCache.Holder holder) {
            holder.modpackoptimizer$cache().open();
        }
    }

    @Inject(method = {"place(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z",
            "m_142674_(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z"}, at = @At("RETURN"), remap = false)
    private void modpackoptimizer$close(FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> info) {
        if (context.level() instanceof StateCache.Holder holder) {
            holder.modpackoptimizer$cache().close();
        }
    }
}
