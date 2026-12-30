package com.collidingplanets.mixin;

import com.collidingplanets.client.SkyMood;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Starlit draws its own stars instead of the vanilla ones and asks nobody how dark the sky is. This lets them come out
 * during a solar eclipse and pale in the light of an explosion. Without Starlit, or with a version that is built
 * differently, nothing happens.
 */
@Pseudo
@Mixin(targets = "dev.starlit.client.render.SkyPainter", remap = false)
public abstract class StarlitMixin {
    @Inject(method = "darkness(FF)F", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void collidingplanets$darkness(CallbackInfoReturnable<Float> info) {
        info.setReturnValue(SkyMood.deepSky(info.getReturnValue()));
    }
}
