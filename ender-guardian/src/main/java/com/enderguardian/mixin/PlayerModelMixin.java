package com.enderguardian.mixin;

import com.enderguardian.client.FeedingArm;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever feeds the dragon stretches out the arm. Both names of the method are listed, for development and for the released game. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},
            at = @At("TAIL"), remap = false)
    private void enderguardian$feed(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo info) {
        FeedingArm.pose((PlayerModel<?>) (Object) this, entity, age);
    }
}
