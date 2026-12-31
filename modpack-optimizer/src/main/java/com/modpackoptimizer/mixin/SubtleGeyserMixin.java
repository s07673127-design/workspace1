package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.BlockEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "einstein.subtle_effects.ticking.GeyserManager", remap = false)
abstract class SubtleGeyserMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$onlyOnItsGround(Level level, BlockState state, BlockPos pos, CallbackInfo info) {
        if (!BlockEffects.geyserGround(state)) {
            info.cancel();
        }
    }
}
