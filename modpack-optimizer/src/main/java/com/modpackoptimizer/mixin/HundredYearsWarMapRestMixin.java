package com.modpackoptimizer.mixin;

import com.modpackoptimizer.Settings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After every row of the campaign map its thread rests for as long as the row took, which is half of a processor core for
 * minutes in a new place. A row that seems to have taken longer makes it rest longer.
 */
@Mixin(targets = "ydmsama.hundred_years_war.main.army.map.MacroMapTileService$SamplingBudget", remap = false)
abstract class HundredYearsWarMapRestMixin {
    @Shadow(remap = false) long start;

    @Inject(method = "finishRow", at = @At("HEAD"), remap = false)
    private void modpackoptimizer$restLonger(CallbackInfo callback) {
        long worked = System.nanoTime() - start;
        // Rests for (100 - share) / share of the work; the mod itself counts the work once.
        start -= worked * (100 - 2L * Settings.HYW_MAP_SHARE) / Settings.HYW_MAP_SHARE;
    }
}
