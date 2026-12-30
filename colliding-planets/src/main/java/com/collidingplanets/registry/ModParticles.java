package com.collidingplanets.registry;

import com.collidingplanets.CollidingPlanets;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, CollidingPlanets.ID);
    public static final RegistryObject<SimpleParticleType> COSMIC_MOTE =
            PARTICLES.register("cosmic_mote", () -> new SimpleParticleType(false));

    private ModParticles() {
    }
}
