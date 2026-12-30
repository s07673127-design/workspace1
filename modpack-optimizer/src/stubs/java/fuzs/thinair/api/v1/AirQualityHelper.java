package fuzs.thinair.api.v1;

import net.minecraft.world.entity.LivingEntity;

public interface AirQualityHelper {
    AirQualityLevel getAirQualityAtLocation(LivingEntity entity);
}
