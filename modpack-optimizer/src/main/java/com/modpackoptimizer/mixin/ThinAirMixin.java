package com.modpackoptimizer.mixin;

import com.modpackoptimizer.Settings;
import com.modpackoptimizer.fix.PlayerChecks;
import fuzs.thinair.api.v1.AirQualityHelper;
import fuzs.thinair.api.v1.AirQualityLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Every breath went through all air bubbles of 25 chunks. */
@Mixin(targets = "fuzs.thinair.handler.TickAirHandler", remap = false)
abstract class ThinAirMixin {
    @Unique private static final PlayerChecks<AirQualityLevel> modpackoptimizer$server = new PlayerChecks<>(Settings.THIN_AIR_TICKS);

    @Redirect(method = "onLivingBreathe", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lfuzs/thinair/api/v1/AirQualityHelper;getAirQualityAtLocation(Lnet/minecraft/world/entity/LivingEntity;)Lfuzs/thinair/api/v1/AirQualityLevel;"))
    private static AirQualityLevel modpackoptimizer$remember(AirQualityHelper helper, LivingEntity entity) {
        if (entity.level().isClientSide) {
            return helper.getAirQualityAtLocation(entity);
        }
        return modpackoptimizer$server.get(entity, BlockPos.containing(entity.getEyePosition()), () -> helper.getAirQualityAtLocation(entity));
    }
}
