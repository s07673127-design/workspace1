package com.collidingplanets;

import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.config.CommonConfig;
import com.collidingplanets.network.SkyNetwork;
import com.collidingplanets.registry.ModParticles;
import com.collidingplanets.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Two planets approach each other for 100 days and collide in the sky. The server only keeps a clock and a list of
 * events and sends both to the players. Nothing in this mod changes blocks, entities or weather.
 */
@Mod(CollidingPlanets.ID)
public final class CollidingPlanets {
    public static final String ID = "collidingplanets";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CollidingPlanets(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        ModSounds.SOUNDS.register(context.getModEventBus());
        ModParticles.PARTICLES.register(context.getModEventBus());
        SkyNetwork.register();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
