package com.bandits;

import com.bandits.client.AlwaysOn;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Bandits.MOD_ID)
public final class Bandits {
    public static final String MOD_ID = "bandits";

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MOD_ID);
    private static final DeferredRegister<Codec<? extends BiomeModifier>> MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, MOD_ID);

    public static final RegistryObject<SoundEvent> DWARF_AMBIENT = sound("entity.dwarf.ambient");
    public static final RegistryObject<SoundEvent> DWARF_HURT = sound("entity.dwarf.hurt");
    public static final RegistryObject<SoundEvent> DWARF_DEATH = sound("entity.dwarf.death");
    public static final RegistryObject<SoundEvent> DWARF_SHOUT = sound("entity.dwarf.shout");

    public Bandits() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        SOUNDS.register(bus);
        MODIFIERS.register("dwarf_bandits", () -> CaveSpawns.CODEC);
        MODIFIERS.register(bus);
        bus.addListener(CaveSpawns::placements);
        MinecraftForge.EVENT_BUS.register(CaveSpawns.class);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            bus.addListener(AlwaysOn::addPacks);
            bus.addListener(AlwaysOn::clayGolems);
        });
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MOD_ID, name)));
    }
}
