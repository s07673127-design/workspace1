package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.PictureAfterFreeze;
import dynamic_fps.impl.DynamicFPSMod;
import dynamic_fps.impl.PowerState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dynamic FPS only leaves pictures out while the window is really behind another one or minimised, whatever it remembers. */
@Mixin(targets = "dynamic_fps.impl.DynamicFPSMod", remap = false)
abstract class DynamicFpsDrawMixin {
    @Shadow(remap = false) static boolean renderedCurrentFrame;

    @Inject(method = "checkForRender()Z", at = @At("RETURN"), cancellable = true, remap = false)
    private static void modpackoptimizer$drawInFront(CallbackInfoReturnable<Boolean> info) {
        // Saving power after a long time without input, or on the player's own key, stays as it is.
        PowerState state = DynamicFPSMod.powerState();
        boolean behind = state == PowerState.HOVERED || state == PowerState.UNFOCUSED || state == PowerState.INVISIBLE;
        if (!info.getReturnValueZ() && behind && !DynamicFPSMod.isForcingLowFPS() && PictureAfterFreeze.inFront()) {
            renderedCurrentFrame = true;
            info.setReturnValue(true);
        }
    }
}
