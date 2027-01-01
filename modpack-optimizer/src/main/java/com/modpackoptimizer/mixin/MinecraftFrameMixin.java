package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.PictureGuard;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See {@link PictureGuard}. */
@Mixin(Minecraft.class)
abstract class MinecraftFrameMixin {
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V"))
    private void modpackoptimizer$beforeWindow(boolean world, CallbackInfo info) {
        PictureGuard.beforeWindow();
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V", shift = At.Shift.AFTER))
    private void modpackoptimizer$afterWindow(boolean world, CallbackInfo info) {
        PictureGuard.afterWindow();
    }
}
