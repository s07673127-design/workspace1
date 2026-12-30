package com.modpackoptimizer.mixin;

import com.modpackoptimizer.Settings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The campaign map samples the land in the background on min(8, cores - 1) threads, right when the world loads. */
@Mixin(targets = "ydmsama.hundred_years_war.main.army.map.MacroMapTileService", remap = false)
abstract class HundredYearsWarMapMixin {
    @Redirect(method = "<init>", remap = false,
            at = @At(value = "INVOKE", target = "Ljava/lang/Runtime;availableProcessors()I", remap = false))
    private int modpackoptimizer$fewerThreads(Runtime runtime) {
        return Math.min(runtime.availableProcessors(), Settings.HYW_MAP_THREADS + 1);
    }
}
