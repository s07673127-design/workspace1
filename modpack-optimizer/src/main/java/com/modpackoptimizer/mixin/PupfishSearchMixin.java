package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.Aside;
import com.pandaismyname1.ultraterraforged.world.worldgen.WorldGenFlags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In a new world Alex's Mobs looks at a random far place twice a second, for up to five minutes, to find where its
 * pupfish will live. UltraTerraForged made a whole tile of land for every look, while the server waited. A quick look is
 * enough, and the server need not wait for it: the looks are taken one after the other on a thread of their own.
 */
@Mixin(targets = "com.github.alexthe666.alexsmobs.world.AMWorldData", remap = false)
abstract class PupfishSearchMixin {
    @Shadow(remap = false)
    private void searchForPupfishChunk() {
        throw new AssertionError();
    }

    @Inject(method = "searchForPupfishChunk", at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$start(CallbackInfo ci) {
        if (!Aside.here()) {
            Aside.run(this::searchForPupfishChunk);
            ci.cancel();
            return;
        }
        WorldGenFlags.enterApproximate();
    }

    @Inject(method = "searchForPupfishChunk", at = @At("RETURN"), remap = false)
    private void modpackoptimizer$end(CallbackInfo ci) {
        WorldGenFlags.leaveApproximate();
    }
}
