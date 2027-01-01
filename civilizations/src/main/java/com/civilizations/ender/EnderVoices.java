package com.civilizations.ender;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Gender;
import com.civilizations.config.CommonConfig;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Men and women of the Endermen speak with their own voices, elders and sentinels with deeper and older ones. The voices take the place of the
 * sounds of the game at the moment they are played, so everything that makes an Enderman speak works as before.
 */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class EnderVoices {
    public enum Speaker {
        MAN, WOMAN, WISE_MAN, WISE_WOMAN
    }

    public enum Kind {
        IDLE, GREET, ANGRY, HURT, DEATH
    }

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Civilizations.MOD_ID);
    private static final Map<Speaker, Map<Kind, RegistryObject<SoundEvent>>> VOICES = new EnumMap<>(Speaker.class);

    static {
        for (Speaker speaker : Speaker.values()) {
            Map<Kind, RegistryObject<SoundEvent>> kinds = new EnumMap<>(Kind.class);
            for (Kind kind : Kind.values()) {
                String name = ("enderman." + speaker + "." + kind).toLowerCase(Locale.ROOT);
                kinds.put(kind, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Civilizations.id(name))));
            }
            VOICES.put(speaker, kinds);
        }
    }

    private EnderVoices() {
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }

    /** Null for Endermen that keep the sounds of the game. */
    @Nullable
    public static Speaker speaker(Entity entity) {
        Citizen citizen = entity instanceof EnderMan && CommonConfig.ENDERMAN_VOICES.get() ? Citizen.active(entity) : null;
        // clients know the gender as the server sent it
        Gender gender = citizen == null ? Gender.NONE : entity.level().isClientSide ? citizen.storedGender() : citizen.gender();
        if (gender == Gender.NONE) {
            return null;
        }
        boolean wise = citizen.is(BuiltinContent.ENDER_ELDER) || citizen.is(BuiltinContent.SENTINEL);
        return gender == Gender.FEMALE ? wise ? Speaker.WISE_WOMAN : Speaker.WOMAN : wise ? Speaker.WISE_MAN : Speaker.MAN;
    }

    @Nullable
    public static SoundEvent voice(Entity entity, Kind kind) {
        Speaker speaker = speaker(entity);
        return speaker == null ? null : VOICES.get(speaker).get(kind).get();
    }

    public static void greet(Entity entity) {
        say(entity, Kind.GREET);
    }

    /** Spoken aloud for everybody near; silent for others than Endermen. */
    public static void say(Entity entity, Kind kind) {
        SoundEvent voice = voice(entity, kind);
        if (voice != null) {
            entity.playSound(voice, 1.0F, 1.0F);
        }
    }

    /** The Enderman a sound comes from: the game only tells the place. */
    @Nullable
    public static EnderMan at(Level level, Vec3 place, double distance) {
        EnderMan best = null;
        double nearest = distance * distance;
        for (EnderMan enderman : level.getEntitiesOfClass(EnderMan.class, AABB.ofSize(place, 2, 8, 2), mob -> true)) {
            double away = Math.min(enderman.position().distanceToSqr(place), enderman.getEyePosition().distanceToSqr(place));
            if (away <= nearest) {
                nearest = away;
                best = enderman;
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void onSound(PlayLevelSoundEvent.AtPosition event) {
        Kind kind = event.getSound() == null ? null : kind(event.getSound().value());
        EnderMan enderman = kind == null ? null : at(event.getLevel(), event.getPosition(), 0.1);
        SoundEvent voice = enderman == null ? null : voice(enderman, kind);
        if (voice != null) {
            event.setSound(Holder.direct(voice));
            // the voices of the game are spread widely; speech sounds wrong far from its own pitch
            event.setNewPitch(1.0F + (event.getNewPitch() - 1.0F) * 0.3F);
        }
    }

    @Nullable
    private static Kind kind(SoundEvent sound) {
        return sound == SoundEvents.ENDERMAN_AMBIENT ? Kind.IDLE : sound == SoundEvents.ENDERMAN_SCREAM ? Kind.ANGRY
                : sound == SoundEvents.ENDERMAN_HURT ? Kind.HURT : sound == SoundEvents.ENDERMAN_DEATH ? Kind.DEATH : null;
    }
}
