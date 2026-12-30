package com.modpackoptimizer.mixin;

import com.modpackoptimizer.Settings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A new thread scanned the blocks around the player as soon as the last one had ended. */
@Mixin(targets = "team.creative.ambientsounds.environment.TerrainEnvironment", remap = false)
abstract class AmbientSoundsMixin {
    @Unique private long modpackoptimizer$last;

    @Inject(method = "analyzeAirPocket", at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$pause(CallbackInfo info) {
        long now = System.nanoTime();
        if (modpackoptimizer$last != 0L && now - modpackoptimizer$last < Settings.AMBIENT_MILLIS * 1_000_000L) {
            info.cancel();
        } else {
            modpackoptimizer$last = now;
        }
    }
}
