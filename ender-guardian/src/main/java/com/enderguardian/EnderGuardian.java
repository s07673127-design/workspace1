package com.enderguardian;

import com.enderguardian.config.ClientConfig;
import com.enderguardian.config.ServerConfig;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.registry.ModRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(EnderGuardian.MOD_ID)
public final class EnderGuardian {
    public static final String MOD_ID = "enderguardian";

    public EnderGuardian(FMLJavaModLoadingContext context) {
        ModRegistry.register(context.getModEventBus());
        GuardianNetwork.register();
        context.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
