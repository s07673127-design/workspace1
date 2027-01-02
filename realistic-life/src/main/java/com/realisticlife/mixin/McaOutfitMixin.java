package com.realisticlife.mixin;

import com.realisticlife.client.McaOutfits;
import forge.net.conczin.mca.client.render.layer.ClothingLayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MCA also paints the sleeve of its outfit on the first person arm; it belongs to the medieval shirt. */
@Mixin(value = ClothingLayer.class, remap = false)
abstract class McaOutfitMixin {
    @Inject(method = "getSkin(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("RETURN"), cancellable = true)
    private void realisticlife$onlyWithShirt(LivingEntity entity, CallbackInfoReturnable<ResourceLocation> callback) {
        if (entity instanceof AbstractClientPlayer player && callback.getReturnValue() != null) {
            callback.setReturnValue(McaOutfits.visible(player, callback.getReturnValue()));
        }
    }
}
