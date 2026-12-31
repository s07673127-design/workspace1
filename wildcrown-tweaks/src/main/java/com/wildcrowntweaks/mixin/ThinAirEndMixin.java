package com.wildcrowntweaks.mixin;

import com.wildcrowntweaks.Config;
import fuzs.thinair.api.v1.AirQualityLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Thin Air suffocates everybody in the End. Its own settings stay as they are; water still drowns. */
@Mixin(targets = "fuzs.thinair.config.ServerConfig", remap = false)
abstract class ThinAirEndMixin {
    @Inject(method = "getAirQualityAtLevelByDimension", at = @At("HEAD"), cancellable = true, remap = false)
    private static void wildcrowntweaks$end(ResourceKey<Level> dimension, int height, CallbackInfoReturnable<AirQualityLevel> info) {
        if (dimension == Level.END && Config.END_SAFE_AIR.get()) {
            info.setReturnValue(AirQualityLevel.GREEN);
        }
    }
}
