package com.realisticlife.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.realisticlife.client.Joints;
import com.realisticlife.client.ToiletAnimation;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forge has no event between posing and drawing a player model. The high priority number places this after the
 * animation mods; it does nothing unless a toilet interaction is running. Both names of the method are listed, the
 * readable one for development and the one of the released game.
 */
@Mixin(value = PlayerModel.class, priority = 2000)
public abstract class PlayerModelMixin {
    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, at = @At("TAIL"), remap = false)
    private void realisticlife$toiletPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float age,
                                          float headYaw, float headPitch, CallbackInfo info) {
        ToiletAnimation.apply((PlayerModel<?>) (Object) this, entity, age);
    }

    @Inject(method = {"translateToHand(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            "m_6002_(Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V"}, at = @At("TAIL"), remap = false)
    private void realisticlife$bentHand(HumanoidArm side, PoseStack pose, CallbackInfo info) {
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        Joints.followLower(side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, pose);
    }
}
