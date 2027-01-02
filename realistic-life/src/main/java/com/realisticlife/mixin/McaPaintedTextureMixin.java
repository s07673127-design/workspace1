package com.realisticlife.mixin;

import com.realisticlife.client.McaOutfits;
import forge.net.conczin.mca.client.render.layer.VillagerLayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MCA only draws pictures that are files; the stained outfits are painted in memory. */
@Mixin(value = VillagerLayer.class, remap = false)
abstract class McaPaintedTextureMixin {
    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void realisticlife$painted(ResourceLocation texture, CallbackInfoReturnable<Boolean> callback) {
        if (McaOutfits.isPainted(texture)) {
            callback.setReturnValue(true);
        }
    }
}
