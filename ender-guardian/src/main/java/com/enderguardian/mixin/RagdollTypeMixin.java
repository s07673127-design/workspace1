package com.enderguardian.mixin;

import com.raiiiden.ragdollified.MobModelHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ragdollified has a body for the dragon but never uses it: it asks the renderer of a mob for its model, and hers is of a special kind. */
@Mixin(targets = "com.raiiiden.ragdollified.client.ClientMobModelHelper", remap = false)
public abstract class RagdollTypeMixin {
    @Inject(method = "getActualModelType", at = @At("HEAD"), cancellable = true, require = 0)
    private static void enderguardian$dragon(LivingEntity entity, CallbackInfoReturnable<MobModelHelper.ModelType> info) {
        if (entity instanceof EnderDragon) {
            info.setReturnValue(MobModelHelper.ModelType.ENDER_DRAGON);
        }
    }
}
