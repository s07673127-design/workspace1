package com.endcataclysm.registry;

import com.endcataclysm.EndCataclysm;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, EndCataclysm.MOD_ID);

    public static final RegistryObject<SimpleParticleType> END_MIST = register("end_mist");
    public static final RegistryObject<SimpleParticleType> ENERGY_RAIN = register("energy_rain");
    public static final RegistryObject<SimpleParticleType> RAIN_SPLASH = register("rain_splash");
    public static final RegistryObject<SimpleParticleType> WIND_STREAK = register("wind_streak");
    public static final RegistryObject<SimpleParticleType> ENERGY_MOTE = register("energy_mote");
    public static final RegistryObject<SimpleParticleType> ENERGY_ARC = register("energy_arc");
    public static final RegistryObject<SimpleParticleType> QUAKE_EMBER = register("quake_ember");
    public static final RegistryObject<SimpleParticleType> STAR_DUST = register("star_dust");

    private ModParticles() {
    }

    private static RegistryObject<SimpleParticleType> register(String name) {
        return PARTICLES.register(name, () -> new SimpleParticleType(false));
    }
}
