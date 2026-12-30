package com.collidingplanets.registry;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.event.CosmicEvent;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, CollidingPlanets.ID);
    /** Played all the time, louder with every day. */
    public static final RegistryObject<SoundEvent> COSMOS = register("ambient.cosmos");
    public static final RegistryObject<SoundEvent> APPROACH = register("finale.approach");
    public static final RegistryObject<SoundEvent> CONTACT = register("finale.contact");
    public static final RegistryObject<SoundEvent> BLAST = register("finale.blast");
    public static final RegistryObject<SoundEvent> AFTERGLOW = register("finale.afterglow");
    public static final RegistryObject<SoundEvent> FIREBALL_BOOM = register("fireball_boom");
    public static final RegistryObject<SoundEvent> SUPERNOVA_BURST = register("supernova_burst");
    public static final RegistryObject<SoundEvent> GALAXIES_PASS = register("galaxies_pass");
    public static final RegistryObject<SoundEvent> MOON_HIT = register("moon_hit");
    public static final RegistryObject<SoundEvent> STARS_CRASH = register("stars_crash");
    public static final RegistryObject<SoundEvent> GIANT_PASSES = register("giant_passes");
    public static final RegistryObject<SoundEvent> ASTEROIDS_CRASH = register("asteroids_crash");
    private static final Map<CosmicEvent, RegistryObject<SoundEvent>> EVENTS = new EnumMap<>(CosmicEvent.class);

    static {
        for (CosmicEvent e : CosmicEvent.values()) {
            EVENTS.put(e, register("event." + e.id()));
        }
    }

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(CollidingPlanets.id(name)));
    }

    /** The sound that belongs to one event and is repeated while it lasts. */
    public static SoundEvent of(CosmicEvent event) {
        return EVENTS.get(event).get();
    }
}
