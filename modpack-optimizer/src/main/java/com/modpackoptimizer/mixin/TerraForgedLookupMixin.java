package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.StreamReads;
import com.pandaismyname1.ultraterraforged.world.worldgen.cell.Cell;
import com.pandaismyname1.ultraterraforged.world.worldgen.heightmap.WorldLookup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reads that only look at the land, not make it, do without a tile: see {@link StreamReads}. */
@Mixin(value = WorldLookup.class, remap = false)
abstract class TerraForgedLookupMixin {
    @Inject(method = "applyAsGenerated", at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$remember(Cell cell, int x, int z, CallbackInfoReturnable<Boolean> result) {
        WorldLookup self = (WorldLookup) (Object) this;
        if (self.approximate() || StreamReads.askingForBiome()) {
            StreamReads.cell(self, cell, x, z);
            result.setReturnValue(false);
        }
    }
}
