package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.AirFill;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import toughasnails.temperature.AreaFill;

@Mixin(targets = "toughasnails.temperature.AreaFill", remap = false)
abstract class ToughAsNailsFillMixin {
    @Inject(method = "fill(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Ltoughasnails/temperature/AreaFill$PositionChecker;I)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$fill(Level level, BlockPos pos, AreaFill.PositionChecker checker, int reach, CallbackInfo info) {
        AirFill.fill(level, pos, checker, reach);
        info.cancel();
    }
}
