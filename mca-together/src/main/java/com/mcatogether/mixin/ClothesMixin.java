package com.mcatogether.mixin;

import com.mcatogether.client.Wear;
import forge.net.conczin.mca.client.render.layer.ClothingLayer;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pajamas and swimwear are drawn in place of the clothes. */
@Mixin(value = ClothingLayer.class, remap = false)
abstract class ClothesMixin {
    @Inject(method = "getSkin(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/resources/ResourceLocation;", at = @At("HEAD"), cancellable = true)
    private void mcatogether$wear(LivingEntity who, CallbackInfoReturnable<ResourceLocation> info) {
        ResourceLocation wear = who instanceof VillagerEntityMCA ? Wear.of(who) : null;
        if (wear != null) {
            info.setReturnValue(wear);
        }
    }
}
