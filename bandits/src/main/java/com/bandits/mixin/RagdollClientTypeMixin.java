package com.bandits.mixin;

import com.bandits.client.Knight;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same for what is asked on the side of the player. */
@Mixin(targets = "com.raiiiden.ragdollified.client.ClientMobModelHelper", remap = false)
abstract class RagdollClientTypeMixin {
    @Inject(method = "getActualModelType", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bandits$getActualModelType(LivingEntity entity, CallbackInfoReturnable<Object> result) {
        if (Knight.is(entity)) {
            result.setReturnValue(Knight.human());
        }
    }
}
