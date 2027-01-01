package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.WorldScale;
import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See {@link WorldScale}. */
@Mixin(Window.class)
abstract class WorldScaleWindowMixin {
    @Inject(method = {"getWidth()I", "m_85441_()I"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$width(CallbackInfoReturnable<Integer> info) {
        if (WorldScale.active()) {
            info.setReturnValue(WorldScale.picture().width);
        }
    }

    @Inject(method = {"getHeight()I", "m_85442_()I"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void modpackoptimizer$height(CallbackInfoReturnable<Integer> info) {
        if (WorldScale.active()) {
            info.setReturnValue(WorldScale.picture().height);
        }
    }
}
