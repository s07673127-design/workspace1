package com.bandits.mixin;

import com.bandits.client.Meshes;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.orcinus.galosphere.client.model.BerserkerModel", remap = false)
abstract class BerserkerModelMixin {
    @Inject(method = "createBodyLayer()Lnet/minecraft/client/model/geom/builders/LayerDefinition;", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bandits$body(CallbackInfoReturnable<LayerDefinition> result) {
        result.setReturnValue(Meshes.brute());
    }
}
