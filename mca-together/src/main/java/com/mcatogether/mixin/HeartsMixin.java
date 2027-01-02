package com.mcatogether.mixin;

import com.mcatogether.Family;
import forge.net.conczin.mca.entity.ai.BreedableRelationship;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The two hug and the screen turns dark. */
@Mixin(value = BreedableRelationship.class, remap = false)
abstract class HeartsMixin {
    @Inject(method = "startProcreating", at = @At("TAIL"), remap = false)
    private void mcatogether$hug(long time, CallbackInfo ci) {
        Family.hug((BreedableRelationship) (Object) this);
    }
}
