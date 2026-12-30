package com.modpackoptimizer.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The mod asks these same questions itself, but only after the biome and a list of settings. */
@Mixin(targets = "einstein.subtle_effects.ticking.FireflyManager", remap = false)
abstract class SubtleFireflyMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$cheapFirst(Level level, BlockPos pos, BlockState state, RandomSource random, CallbackInfo info) {
        if (state.isSolidRender(level, pos) || !state.getFluidState().isEmpty()) {
            info.cancel();
            return;
        }
        float time = level.getDayTime() % 24000.0F;
        if (!(time > 13000.0F && time < 23000.0F) && level.getBrightness(LightLayer.SKY, pos) != 0
                || level.getBrightness(LightLayer.BLOCK, pos) > 5) {
            info.cancel();
        }
    }
}
