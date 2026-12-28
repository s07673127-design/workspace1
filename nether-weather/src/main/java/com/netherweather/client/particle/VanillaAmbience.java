package com.netherweather.client.particle;

import com.netherweather.NetherWeather;
import com.netherweather.client.ClientWeather;
import com.netherweather.weather.WeatherStage;
import net.minecraft.client.particle.AshParticle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SuspendedParticle;
import net.minecraft.client.particle.WhiteAshParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Fades out vanilla's sparse biome specks while this mod's weather fades in. Clear weather keeps them all. */
@Mod.EventBusSubscriber(modid = NetherWeather.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VanillaAmbience {
    private VanillaAmbience() {
    }

    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ParticleTypes.ASH, sprites -> fading(new AshParticle.Provider(sprites)));
        event.registerSpriteSet(ParticleTypes.WHITE_ASH, sprites -> fading(new WhiteAshParticle.Provider(sprites)));
        event.registerSpriteSet(ParticleTypes.CRIMSON_SPORE,
                sprites -> fading(new SuspendedParticle.CrimsonSporeProvider(sprites)));
        event.registerSpriteSet(ParticleTypes.WARPED_SPORE,
                sprites -> fading(new SuspendedParticle.WarpedSporeProvider(sprites)));
    }

    private static ParticleProvider<SimpleParticleType> fading(ParticleProvider<SimpleParticleType> vanilla) {
        return (type, level, x, y, z, dx, dy, dz) -> {
            ClientWeather weather = ClientWeather.get();
            if (weather.isActive()) {
                int zone = weather.map().zoneAt(x, z);
                if (zone >= 0 && level.random.nextFloat() < weather.intensity(zone) / WeatherStage.LIGHT_LEVEL) {
                    return null;
                }
            }
            return vanilla.createParticle(type, level, x, y, z, dx, dy, dz);
        };
    }
}
