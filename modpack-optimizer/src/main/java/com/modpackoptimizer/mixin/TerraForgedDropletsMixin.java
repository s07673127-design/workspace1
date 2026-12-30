package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.Droplets;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.Tile;
import com.pandaismyname1.ultraterraforged.world.worldgen.tile.filter.Modifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See {@link Droplets}. For 1.0.4 alone: 1.0.5 changed the rules of the rain. */
@Mixin(targets = "com.pandaismyname1.ultraterraforged.world.worldgen.tile.filter.Erosion", remap = false)
abstract class TerraForgedDropletsMixin {
    @Shadow(remap = false) private float erodeSpeed;
    @Shadow(remap = false) private float depositSpeed;
    @Shadow(remap = false) private float initialSpeed;
    @Shadow(remap = false) private float initialWaterVolume;
    @Shadow(remap = false) private int maxDropletLifetime;
    @Shadow(remap = false) private int[][] erosionBrushIndices;
    @Shadow(remap = false) private float[][] erosionBrushWeights;
    @Shadow(remap = false) private int seed;
    @Shadow(remap = false) private Modifier modifier;

    @Inject(method = "apply(Lcom/pandaismyname1/ultraterraforged/world/worldgen/tile/Tile;III)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$rain(Tile tile, int tileX, int tileZ, int perChunk, CallbackInfo ci) {
        Droplets.run(tile, perChunk, new Droplets.Rules(erodeSpeed, depositSpeed, initialSpeed, initialWaterVolume,
                maxDropletLifetime, seed, modifier, erosionBrushIndices, erosionBrushWeights));
        ci.cancel();
    }
}
