package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.ErosionCells;
import com.pandaismyname1.ultraterraforged.world.worldgen.noise.module.Noise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See {@link ErosionCells}. */
@Mixin(targets = "com.pandaismyname1.ultraterraforged.world.worldgen.noise.module.Erosion", remap = false)
abstract class TerraForgedErosionMixin {
    @Shadow(remap = false) @Final private Noise input;
    @Shadow(remap = false) @Final private int seed;
    @Unique private final ThreadLocal<ErosionCells> modpackoptimizer$cells = ThreadLocal.withInitial(ErosionCells::new);

    @Inject(method = "getSingleErosionValue(FFF[F)F", at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$known(float x, float z, float grid, float[] unused, CallbackInfoReturnable<Float> result) {
        result.setReturnValue(modpackoptimizer$cells.get().value(input, seed, x, z, grid));
    }
}
