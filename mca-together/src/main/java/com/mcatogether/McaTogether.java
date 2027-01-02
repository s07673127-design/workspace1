package com.mcatogether;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(McaTogether.ID)
public final class McaTogether {
    public static final String ID = "mcatogether";

    public McaTogether() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        Sounds.ALL.register(FMLJavaModLoadingContext.get().getModEventBus());
        Shop.register(FMLJavaModLoadingContext.get().getModEventBus());
        Table.register(FMLJavaModLoadingContext.get().getModEventBus());
        Bath.register(FMLJavaModLoadingContext.get().getModEventBus());
        Net.register();
        MinecraftForge.EVENT_BUS.register(Events.class);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }
}
