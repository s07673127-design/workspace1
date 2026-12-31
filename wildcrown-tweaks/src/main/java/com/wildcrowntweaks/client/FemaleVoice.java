package com.wildcrowntweaks.client;

import com.wildcrowntweaks.Config;
import com.wildcrowntweaks.WildcrownTweaks;
import forge.net.conczin.mca.MCAClient;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** The cough of KeepItHealthy is a man's. Women get the female cough that Minecraft Comes Alive brings along. */
@Mod.EventBusSubscriber(modid = WildcrownTweaks.MOD_ID, value = Dist.CLIENT)
public final class FemaleVoice {
    private static final ResourceLocation COUGH = new ResourceLocation("kih", "com.simpfey.cough");
    private static final ResourceLocation FEMALE_COUGH = new ResourceLocation("mca", "villager.female.cough");

    private FemaleVoice() {
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        var level = Minecraft.getInstance().level;
        if (sound == null || level == null || !sound.getLocation().equals(COUGH) || !Config.FEMALE_VOICE.get() || !ModList.get().isLoaded("mca")) {
            return;
        }
        // The sound does not say whose it is, but it is played exactly where that player stands.
        Player player = level.getNearestPlayer(sound.getX(), sound.getY(), sound.getZ(), 3.0D, false);
        if (player != null && Mca.isFemale(player)) {
            RandomSource random = SoundInstance.createUnseededRandom();
            event.setSound(new SimpleSoundInstance(FEMALE_COUGH, sound.getSource(), 1.0F, 0.95F + random.nextFloat() * 0.1F, random, false, 0,
                    sound.getAttenuation(), sound.getX(), sound.getY(), sound.getZ(), false));
        }
    }

    /** Apart, because MCA may be missing. */
    private static final class Mca {
        private static boolean isFemale(Player player) {
            return MCAClient.getPlayerData(player.getUUID()).map(data -> data.getGenetics().getGender() == Gender.FEMALE).orElse(false);
        }
    }
}
