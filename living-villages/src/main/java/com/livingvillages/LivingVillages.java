package com.livingvillages;

import com.livingvillages.boat.BoatEscape;
import com.livingvillages.config.VillageConfig;
import com.livingvillages.golem.GolemEvents;
import com.livingvillages.network.VillageNetwork;
import com.livingvillages.village.VillageCommand;
import com.livingvillages.village.VillageEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(LivingVillages.ID)
public final class LivingVillages {
    public static final String ID = "livingvillages";

    public LivingVillages() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, VillageConfig.SPEC);
        VillageNetwork.register();
        MinecraftForge.EVENT_BUS.register(VillageEvents.class);
        MinecraftForge.EVENT_BUS.register(GolemEvents.class);
        MinecraftForge.EVENT_BUS.register(BoatEscape.class);
        MinecraftForge.EVENT_BUS.addListener(VillageCommand::register);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }
}
