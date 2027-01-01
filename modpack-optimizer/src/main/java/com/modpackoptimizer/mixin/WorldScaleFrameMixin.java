package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.WorldScale;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See {@link WorldScale}. */
@Mixin(value = GameRenderer.class, priority = 500)
abstract class WorldScaleFrameMixin {
    @Inject(method = {"renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V", "m_109089_(FJLcom/mojang/blaze3d/vertex/PoseStack;)V"},
            at = @At("HEAD"), remap = false)
    private void modpackoptimizer$begin(float partialTick, long nanos, PoseStack pose, CallbackInfo info) {
        WorldScale.begin(Minecraft.getInstance());
    }

    @Inject(method = {"renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V", "m_109089_(FJLcom/mojang/blaze3d/vertex/PoseStack;)V"},
            at = @At("RETURN"), remap = false)
    private void modpackoptimizer$end(float partialTick, long nanos, PoseStack pose, CallbackInfo info) {
        WorldScale.end(Minecraft.getInstance());
    }
}
