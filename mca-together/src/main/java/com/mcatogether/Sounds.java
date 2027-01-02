package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The sounds of the toilet; women and men have their own voices. */
final class Sounds {
    static final DeferredRegister<SoundEvent> ALL = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, McaTogether.ID);
    private static final RegistryObject<SoundEvent> STRAIN_MALE = sound("strain_male");
    private static final RegistryObject<SoundEvent> STRAIN_FEMALE = sound("strain_female");
    private static final RegistryObject<SoundEvent> RELIEF_MALE = sound("relief_male");
    private static final RegistryObject<SoundEvent> RELIEF_FEMALE = sound("relief_female");
    static final RegistryObject<SoundEvent> DROPS = sound("drops");
    static final RegistryObject<SoundEvent> PLOP = sound("plop");
    static final RegistryObject<SoundEvent> FART = sound("fart");

    private Sounds() {
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return ALL.register("toilet." + name, () -> SoundEvent.createVariableRangeEvent(McaTogether.id("toilet." + name)));
    }

    static void strains(VillagerEntityMCA npc, float volume) {
        voice(npc, STRAIN_MALE, STRAIN_FEMALE, volume);
    }

    static void relieved(VillagerEntityMCA npc) {
        voice(npc, RELIEF_MALE, RELIEF_FEMALE, 0.6F);
    }

    private static void voice(VillagerEntityMCA npc, RegistryObject<SoundEvent> male, RegistryObject<SoundEvent> female, float volume) {
        play(npc, npc.getGenetics().getGender() == Gender.FEMALE ? female : male, npc.position().add(0, npc.getEyeHeight(), 0), volume);
    }

    static void play(VillagerEntityMCA npc, RegistryObject<SoundEvent> sound, Vec3 at, float volume) {
        if (Config.TOILET_SOUNDS.get()) {
            npc.level().playSound(null, at.x, at.y, at.z, sound.get(), SoundSource.NEUTRAL, volume, 0.95F + npc.getRandom().nextFloat() * 0.1F);
        }
    }
}
