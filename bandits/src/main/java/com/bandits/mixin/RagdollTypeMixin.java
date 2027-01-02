package com.bandits.mixin;

import com.bandits.client.Knight;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The iron golem with the look of a woman falls like a human of her size. */
@Mixin(targets = "com.raiiiden.ragdollified.MobModelHelper", remap = false)
abstract class RagdollTypeMixin {
    @Inject(method = "humanoidMeshScale", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bandits$humanoidMeshScale(String type, CallbackInfoReturnable<Float> result) {
        if (Knight.is(type)) {
            result.setReturnValue(Knight.SIZE);
        }
    }

    @Inject(method = "getModelTypeFromMobType", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bandits$getModelTypeFromMobType(String type, CallbackInfoReturnable<Object> result) {
        if (Knight.is(type)) {
            result.setReturnValue(Knight.human());
        }
    }

    @Inject(method = "getModelTypeFromEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bandits$getModelTypeFromEntity(LivingEntity entity, CallbackInfoReturnable<Object> result) {
        if (Knight.is(entity)) {
            result.setReturnValue(Knight.human());
        }
    }
}
