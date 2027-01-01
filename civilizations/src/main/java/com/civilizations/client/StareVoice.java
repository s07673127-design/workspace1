package com.civilizations.client;

import com.civilizations.Civilizations;
import com.civilizations.ender.EnderVoices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The cry of an Enderman that was stared at is made by the client alone. */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID, value = Dist.CLIENT)
public final class StareVoice {
    private StareVoice() {
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft minecraft = Minecraft.getInstance();
        if (sound == null || minecraft.level == null || !sound.getLocation().equals(SoundEvents.ENDERMAN_STARE.getLocation())) {
            return;
        }
        EnderMan enderman = EnderVoices.at(minecraft.level, new Vec3(sound.getX(), sound.getY(), sound.getZ()), 0.6);
        SoundEvent voice = enderman == null ? null : EnderVoices.voice(enderman, EnderVoices.Kind.ANGRY);
        if (voice != null) {
            event.setSound(new EntityBoundSoundInstance(voice, SoundSource.HOSTILE, 1.5F, 1.0F, enderman, minecraft.level.random.nextLong()));
        }
    }
}
