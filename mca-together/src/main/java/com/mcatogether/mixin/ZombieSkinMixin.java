package com.mcatogether.mixin;

import com.mcatogether.client.BanditLooks;
import forge.net.conczin.mca.client.render.layer.SkinLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SkinLayer.class, remap = false)
abstract class ZombieSkinMixin {
    @Inject(method = "getSkin(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/resources/ResourceLocation;", at = @At("HEAD"), cancellable = true)
    private void mcatogether$bandit(LivingEntity who, CallbackInfoReturnable<ResourceLocation> info) {
        ResourceLocation look = BanditLooks.of(who);
        if (look != null) {
            info.setReturnValue(look);
        }
    }

    @Inject(method = "getColor(Lnet/minecraft/world/entity/LivingEntity;F)[F", at = @At("HEAD"), cancellable = true)
    private void mcatogether$asPainted(LivingEntity who, float partialTick, CallbackInfoReturnable<float[]> info) {
        if (BanditLooks.of(who) != null) {
            info.setReturnValue(new float[]{1, 1, 1});
        }
    }
}
