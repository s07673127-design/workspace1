package com.netherweather;

import com.mojang.logging.LogUtils;
import com.netherweather.config.ClientConfig;
import com.netherweather.config.CommonConfig;
import com.netherweather.network.WeatherNetwork;
import com.netherweather.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Mod entry point. Game logic is attached through the {@code @EventBusSubscriber} classes. */
@Mod(NetherWeather.MOD_ID)
public final class NetherWeather {
    public static final String MOD_ID = "netherweather";
    public static final Logger LOGGER = LogUtils.getLogger();

    public NetherWeather(FMLJavaModLoadingContext context) {
        ModSounds.SOUNDS.register(context.getModEventBus());
        context.getModEventBus().addListener((FMLCommonSetupEvent event) -> event.enqueueWork(WeatherNetwork::register));
        context.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
