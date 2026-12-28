package com.endcataclysm.registry;

import com.endcataclysm.EndCataclysm;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, EndCataclysm.MOD_ID);

    public static final RegistryObject<SoundEvent> FOG_LOOP = register("ambient.fog");
    public static final RegistryObject<SoundEvent> RAIN_LOOP = register("ambient.rain");
    public static final RegistryObject<SoundEvent> WIND_LOOP = register("ambient.wind");
    public static final RegistryObject<SoundEvent> AURORA_LOOP = register("ambient.aurora");
    public static final RegistryObject<SoundEvent> STORM_LOOP = register("ambient.storm");
    public static final RegistryObject<SoundEvent> THUNDER = register("storm.thunder");
    public static final RegistryObject<SoundEvent> THUNDER_DISTANT = register("storm.thunder_distant");
    public static final RegistryObject<SoundEvent> QUAKE_LOOP = register("quake.rumble");
    public static final RegistryObject<SoundEvent> QUAKE_WAVE = register("quake.wave");
    public static final RegistryObject<SoundEvent> SUPERNOVA_CHARGE = register("supernova.charge");
    public static final RegistryObject<SoundEvent> SUPERNOVA_SWELL = register("supernova.swell");
    public static final RegistryObject<SoundEvent> SUPERNOVA_BLAST = register("supernova.blast");
    public static final RegistryObject<SoundEvent> SUPERNOVA_AFTERMATH = register("supernova.aftermath");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(EndCataclysm.id(name)));
    }
}
