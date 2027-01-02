package com.bandits.mixin;

import com.bandits.client.Knight;
import net.minecraft.client.model.HumanoidModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** And her body. */
@Mixin(targets = "com.raiiiden.ragdollified.client.ClientMobModelCache", remap = false)
abstract class RagdollModelMixin {
    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bandits$getModel(String type, CallbackInfoReturnable<HumanoidModel<?>> result) {
        if (Knight.is(type)) {
            result.setReturnValue(Knight.model());
        }
    }
}
