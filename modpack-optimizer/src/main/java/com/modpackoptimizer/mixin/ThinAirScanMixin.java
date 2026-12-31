package com.modpackoptimizer.mixin;

import com.modpackoptimizer.fix.AirScan;
import fuzs.thinair.api.v1.AirQualityLevel;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "fuzs.thinair.handler.AirBubbleTracker", remap = false)
abstract class ThinAirScanMixin {
    @Inject(method = "collectAirQualityPositions", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modpackoptimizer$skipPlainParts(LevelChunk chunk, BlockPos start, Map<BlockPos, AirQualityLevel> found,
                                                        CallbackInfoReturnable<BlockPos> info) {
        AirScan.collect(chunk, found, AirQualityLevel::getAirQualityFromBlock);
        info.setReturnValue(null); // null: the whole chunk is done
    }
}
