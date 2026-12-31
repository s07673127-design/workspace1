package com.realisticlife.mixin;

import com.realisticlife.client.ToiletAnimation;
import forge.net.conczin.mca.client.model.PlayerEntityExtendedModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MCA turns the chest of its figure with the body but leaves it at the place of an upright one. */
@Mixin(value = PlayerEntityExtendedModel.class, remap = false)
public abstract class McaPlayerModelMixin {
    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, at = @At("TAIL"), remap = false)
    private void realisticlife$chestFollowsBody(LivingEntity entity, float limbSwing, float limbSwingAmount, float age,
                                                float headYaw, float headPitch, CallbackInfo info) {
        ToiletAnimation.alignChest((PlayerEntityExtendedModel<?>) (Object) this, entity);
    }
}
