package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.LastBiome;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Elysium API looks up the biome of every place to see whether it has one to put there instead, then the game looks it up
 * again. The second answer is always the same as the first. The method comes from TerraBlender, hence the later priority.
 */
@Mixin(value = Climate.ParameterList.class, priority = 1500)
abstract class TerraBlenderTwiceMixin {
    @Inject(method = "findValuePositional", at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$known(Climate.TargetPoint point, int x, int y, int z, CallbackInfoReturnable<Object> info) {
        Object known = LastBiome.get().known(this, point, x, y, z);
        if (known != null) {
            info.setReturnValue(known);
        }
    }

    @Inject(method = "findValuePositional", at = @At("RETURN"), remap = false)
    private void modpackoptimizer$keep(Climate.TargetPoint point, int x, int y, int z, CallbackInfoReturnable<Object> info) {
        LastBiome.get().keep(this, point, x, y, z, info.getReturnValue());
    }
}
