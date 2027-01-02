package com.wildcrowntweaks;

import com.wildcrowntweaks.creeper.BabyCreeper;
import com.wildcrowntweaks.creeper.CreeperEvents;
import com.wildcrowntweaks.mobs.AnimaliumEvents;
import com.wildcrowntweaks.mobs.EndEvents;
import com.wildcrowntweaks.mobs.QuietEvents;
import com.wildcrowntweaks.voice.Genders;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(WildcrownTweaks.MOD_ID)
public final class WildcrownTweaks {
    public static final String MOD_ID = "wildcrowntweaks";
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final RegistryObject<EntityType<BabyCreeper>> BABY_CREEPER = ENTITIES.register("baby_creeper",
            () -> EntityType.Builder.<BabyCreeper>of(BabyCreeper::new, MobCategory.MONSTER).sized(0.3F, 0.85F).clientTrackingRange(8)
                    .build("baby_creeper"));

    public WildcrownTweaks() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> event.put(BABY_CREEPER.get(), Creeper.createAttributes().build()));
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, com.wildcrowntweaks.client.HandsConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(CreeperEvents.class);
        MinecraftForge.EVENT_BUS.register(AnimaliumEvents.class);
        MinecraftForge.EVENT_BUS.register(EndEvents.class);
        MinecraftForge.EVENT_BUS.register(QuietEvents.class);
        com.wildcrowntweaks.mobs.Expecting.register();
        Genders.register();
    }
}
