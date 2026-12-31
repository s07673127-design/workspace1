package com.realisticlife;

import com.mojang.logging.LogUtils;
import com.realisticlife.clothing.ClothingWashing;
import com.realisticlife.compat.CuriosCompat;
import com.realisticlife.config.ClientConfig;
import com.realisticlife.config.CommonConfig;
import com.realisticlife.network.LifeNetwork;
import com.realisticlife.registry.ModBlocks;
import com.realisticlife.registry.ModFluids;
import com.realisticlife.registry.ModItems;
import com.realisticlife.registry.ModMenus;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Addon for Minecraft Comes Alive and Tough As Nails. */
@Mod(RealisticLife.MOD_ID)
public final class RealisticLife {
    public static final String MOD_ID = "realisticlife";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RealisticLife(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        ModFluids.register(bus);
        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        ModItems.TABS.register(bus);
        ModMenus.MENUS.register(bus);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            LifeNetwork.register();
            ClothingWashing.registerCauldron();
            CuriosCompat.register();
        }));
        context.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
