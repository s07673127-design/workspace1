package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.WorldScale;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See {@link WorldScale}. */
@Mixin(Minecraft.class)
abstract class WorldScalePictureMixin {
    @Inject(method = {"getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;", "m_91385_()Lcom/mojang/blaze3d/pipeline/RenderTarget;"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$small(CallbackInfoReturnable<RenderTarget> info) {
        if (WorldScale.active()) {
            info.setReturnValue(WorldScale.picture());
        }
    }
}
