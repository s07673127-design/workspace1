package com.endcataclysm.client;

import com.endcataclysm.EndCataclysm;
import com.endcataclysm.client.particle.EndParticles;
import com.endcataclysm.registry.ModParticles;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EndCataclysm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.END_MIST.get(), sprites -> EndParticles.provider(sprites, EndParticles.Mist::new));
        event.registerSpriteSet(ModParticles.ENERGY_RAIN.get(), sprites -> EndParticles.provider(sprites, EndParticles.Rain::new));
        event.registerSpriteSet(ModParticles.RAIN_SPLASH.get(), sprites -> EndParticles.provider(sprites, EndParticles.Splash::new));
        event.registerSpriteSet(ModParticles.WIND_STREAK.get(), sprites -> EndParticles.provider(sprites, EndParticles.Wind::new));
        event.registerSpriteSet(ModParticles.ENERGY_MOTE.get(), sprites -> EndParticles.provider(sprites, EndParticles.Mote::new));
        event.registerSpriteSet(ModParticles.ENERGY_ARC.get(), sprites -> EndParticles.provider(sprites, EndParticles.Arc::new));
        event.registerSpriteSet(ModParticles.QUAKE_EMBER.get(), sprites -> EndParticles.provider(sprites, EndParticles.Ember::new));
        event.registerSpriteSet(ModParticles.STAR_DUST.get(), sprites -> EndParticles.provider(sprites, EndParticles.StarDust::new));
    }
}
