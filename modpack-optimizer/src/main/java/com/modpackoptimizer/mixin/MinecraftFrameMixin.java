package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.PictureGuard;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See {@link PictureGuard}. Both the names of the development and of the released game. */
@Mixin(value = Minecraft.class, remap = false)
abstract class MinecraftFrameMixin {
    @Inject(method = {"runTick(Z)V", "m_91383_(Z)V"}, remap = false, at = {
            @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V", remap = false),
            @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;m_83938_(II)V", remap = false)})
    private void modpackoptimizer$beforeWindow(boolean world, CallbackInfo info) {
        PictureGuard.beforeWindow();
    }

    @Inject(method = {"runTick(Z)V", "m_91383_(Z)V"}, remap = false, at = {
            @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V", shift = At.Shift.AFTER, remap = false),
            @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;m_83938_(II)V", shift = At.Shift.AFTER, remap = false)})
    private void modpackoptimizer$afterWindow(boolean world, CallbackInfo info) {
        PictureGuard.afterWindow();
    }
}
