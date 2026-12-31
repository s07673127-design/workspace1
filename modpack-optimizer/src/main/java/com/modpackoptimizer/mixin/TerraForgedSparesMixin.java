package com.modpackoptimizer.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Up to 100 empty tiles (470 MB) were kept for ever for later use; a few do as well. */
@Mixin(targets = "com.pandaismyname1.ultraterraforged.world.worldgen.tile.TileGenerator", remap = false)
abstract class TerraForgedSparesMixin {
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 100), remap = false)
    private int modpackoptimizer$fewerSpares(int spares) {
        return 6;
    }
}
