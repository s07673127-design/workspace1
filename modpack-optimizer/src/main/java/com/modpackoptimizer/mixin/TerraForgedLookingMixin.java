package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.StreamReads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Threads that only look at far land always get the quick answer: see {@link StreamReads#lookingThread}. */
@Mixin(targets = "com.pandaismyname1.ultraterraforged.world.worldgen.WorldGenFlags", remap = false)
abstract class TerraForgedLookingMixin {
    @Inject(method = "approximateLookups", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$look(CallbackInfoReturnable<Boolean> result) {
        if (StreamReads.lookingThread()) {
            result.setReturnValue(true);
        }
    }
}
