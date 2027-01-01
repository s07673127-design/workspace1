package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.WorldScale;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The pictures for glowing outlines and for the "fabulous" transparency are as small as the world itself. See {@link WorldScale}. */
@Mixin(LevelRenderer.class)
abstract class WorldScaleOutlineMixin {
    @ModifyVariable(method = {"resize(II)V", "m_109487_(II)V"}, at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private int modpackoptimizer$width(int width) {
        return WorldScale.of(width);
    }

    @ModifyVariable(method = {"resize(II)V", "m_109487_(II)V"}, at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false)
    private int modpackoptimizer$height(int height) {
        return WorldScale.of(height);
    }

    // One of the two exists: the first in development, the second in the released game.
    @Redirect(method = {"initOutline()V", "initTransparency()V"}, require = 0, remap = false,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/PostChain;resize(II)V", remap = false))
    private void modpackoptimizer$chain(PostChain chain, int width, int height) {
        chain.resize(WorldScale.of(width), WorldScale.of(height));
    }

    @Redirect(method = {"m_109482_()V", "m_109833_()V"}, require = 0, remap = false,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/PostChain;m_110025_(II)V", remap = false))
    private void modpackoptimizer$chainOfTheGame(PostChain chain, int width, int height) {
        chain.resize(WorldScale.of(width), WorldScale.of(height));
    }
}
