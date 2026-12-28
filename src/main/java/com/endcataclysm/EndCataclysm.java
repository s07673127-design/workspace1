package com.endcataclysm;

import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.config.CommonConfig;
import com.endcataclysm.network.ECNetwork;
import com.endcataclysm.registry.ModParticles;
import com.endcataclysm.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Mod entry point. Game logic is attached through the {@code @EventBusSubscriber} classes. */
@Mod(EndCataclysm.MOD_ID)
public final class EndCataclysm {
    public static final String MOD_ID = "endcataclysm";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EndCataclysm(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();
        ModSounds.SOUNDS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        modBus.addListener(this::commonSetup);

        context.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ECNetwork::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
