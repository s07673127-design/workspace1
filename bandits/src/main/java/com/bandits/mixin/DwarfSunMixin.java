package com.bandits.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dwarf bandits are alive, so the sun does not burn them. */
@Mixin(targets = "net.nyra.dwarfstyranny.entity.SkeletonDwarfVanillaBehavior", remap = false)
abstract class DwarfSunMixin {
    @Inject(method = "burnInSunlight", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bandits$stayCool(CallbackInfo info) {
        info.cancel();
    }
}
