package com.mcatogether.mixin;

import com.mcatogether.client.BanditLooks;
import com.mojang.blaze3d.vertex.PoseStack;
import forge.net.conczin.mca.client.render.layer.SkinLayer;
import forge.net.conczin.mca.client.render.layer.VillagerLayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The picture of a bandit has a face, hair and clothes of its own; those of the villager are left out. */
@Mixin(value = VillagerLayer.class, remap = false)
abstract class ZombieLooksMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void mcatogether$bandit(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity who, float walk, float speed, float partialTick, float age,
                                    float yaw, float pitch, CallbackInfo info) {
        if (!((Object) this instanceof SkinLayer<?, ?>) && BanditLooks.of(who) != null) {
            info.cancel();
        }
    }
}
