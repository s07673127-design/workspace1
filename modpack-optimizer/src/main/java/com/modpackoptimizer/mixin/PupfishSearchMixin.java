package com.modpackoptimizer.mixin;

import com.pandaismyname1.ultraterraforged.world.worldgen.WorldGenFlags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In a new world Alex's Mobs looks at a random far place twice a second, for up to five minutes, to find where its
 * pupfish will live. UltraTerraForged made a whole tile of land for every look, while the server waited. A quick look is enough.
 */
@Mixin(targets = "com.github.alexthe666.alexsmobs.world.AMWorldData", remap = false)
abstract class PupfishSearchMixin {
    @Inject(method = "searchForPupfishChunk", at = @At("HEAD"), remap = false)
    private void modpackoptimizer$start(CallbackInfo ci) {
        WorldGenFlags.enterApproximate();
    }

    @Inject(method = "searchForPupfishChunk", at = @At("RETURN"), remap = false)
    private void modpackoptimizer$end(CallbackInfo ci) {
        WorldGenFlags.leaveApproximate();
    }
}
