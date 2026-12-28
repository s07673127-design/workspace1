package com.civilizations;

import com.civilizations.config.ClientConfig;
import com.civilizations.config.CommonConfig;
import com.civilizations.network.CivNetwork;
import com.civilizations.quest.Objectives;
import com.civilizations.registry.ModRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Two civilizations living inside vanilla Minecraft: Piglins and Endermen. */
@Mod(Civilizations.MOD_ID)
public final class Civilizations {
    public static final String MOD_ID = "civilizations";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Civilizations(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        ModRegistry.register(bus);
        BuiltinContent.register();
        Objectives.registerBuiltin();
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(CivNetwork::register));
        context.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
