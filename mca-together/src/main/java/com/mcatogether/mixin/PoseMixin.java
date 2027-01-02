package com.mcatogether.mixin;

import com.mcatogether.client.Belly;
import com.mcatogether.client.Poses;
import com.mcatogether.client.Wear;
import com.mcatogether.client.Worn;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.AbstractVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Right after a figure was posed, before it is drawn. The two methods are the same place under the names of development and of the game. */
@Mixin(value = LivingEntityRenderer.class, priority = 1500)
abstract class PoseMixin {
    @Inject(method = {"render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            "m_7392_(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER),
            remap = false, require = 0)
    private void mcatogether$pose(LivingEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        mcatogether$apply(entity, partialTick, pose, buffers, light);
    }

    @Inject(method = {"render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            "m_7392_(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;m_6973_(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER),
            remap = false, require = 0)
    private void mcatogether$poseInGame(LivingEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        mcatogether$apply(entity, partialTick, pose, buffers, light);
    }

    private void mcatogether$apply(LivingEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        EntityModel<?> model = ((LivingEntityRenderer<?, ?>) (Object) this).getModel();
        if (model instanceof HumanoidModel<?> figure && (entity instanceof Player || entity instanceof AbstractVillager)) {
            Poses.apply(figure, entity, partialTick);
            Belly.draw(figure, entity, pose, buffers, light);
            Wear.draw(figure, entity, pose, buffers, light);
            Worn.draw(figure, entity, pose, buffers, light, partialTick);
        }
    }
}
