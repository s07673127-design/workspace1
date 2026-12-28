package com.netherweather.registry;

import com.netherweather.NetherWeather;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, NetherWeather.MOD_ID);

    public static final RegistryObject<SoundEvent> WIND = register("weather.wind");
    public static final RegistryObject<SoundEvent> EMBER_STORM = register("weather.ember_storm");
    public static final RegistryObject<SoundEvent> SPORE_STORM = register("weather.spore_storm");
    public static final RegistryObject<SoundEvent> SOUL_STORM = register("weather.soul_storm");
    public static final RegistryObject<SoundEvent> ASH_STORM = register("weather.ash_storm");
    public static final RegistryObject<SoundEvent> RUMBLE = register("weather.rumble");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(NetherWeather.id(name)));
    }
}
