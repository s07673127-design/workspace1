package com.wildcrowntweaks.client;

import com.wildcrowntweaks.Config;
import com.wildcrowntweaks.WildcrownTweaks;
import com.wildcrowntweaks.voice.Genders;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Map;

/**
 * KeepItHealthy coughs and Exhausted pants with the voice of a man. Women get the female cough that Minecraft Comes Alive brings
 * along, and a breath of their own.
 */
@Mod.EventBusSubscriber(modid = WildcrownTweaks.MOD_ID, value = Dist.CLIENT)
public final class FemaleVoice {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation COUGH = new ResourceLocation("kih", "com.simpfey.cough");
    private static final ResourceLocation FEMALE_COUGH = new ResourceLocation("mca", "villager.female.cough");
    /** Exhausted plays the first one when the stamina gets low and the second one when it is almost gone. */
    private static final Map<ResourceLocation, ResourceLocation> BREATHS = Map.of(
            new ResourceLocation("exhausted", "negative_1"), new ResourceLocation(WildcrownTweaks.MOD_ID, "female.breath_light"),
            new ResourceLocation("exhausted", "negative_2"), new ResourceLocation(WildcrownTweaks.MOD_ID, "female.breath_heavy"));

    /** What KeepItHealthy writes into the chat of the player who coughs. */
    private static final String COUGH_MESSAGE = "*cough cough*";
    private static final long SAME_COUGH_MILLIS = 1500L;

    @Nullable private static SoundInstance breath;
    private static long lastCough;

    private FemaleVoice() {
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft minecraft = Minecraft.getInstance();
        if (sound == null || minecraft.level == null || minecraft.player == null || !Config.FEMALE_VOICE.get()) {
            return;
        }
        RandomSource random = SoundInstance.createUnseededRandom();
        float pitch = 0.97F + random.nextFloat() * 0.06F;
        if (sound.getLocation().equals(COUGH)) {
            // The sound does not say whose it is, but it is played exactly where that player stands.
            lastCough = Util.getMillis();
            Player player = minecraft.level.getNearestPlayer(sound.getX(), sound.getY(), sound.getZ(), 3.0D, false);
            if (player != null && Genders.isWoman(player.getUUID())) {
                LOGGER.debug("Female cough for {}", player.getScoreboardName());
                event.setSound(new SimpleSoundInstance(FEMALE_COUGH, sound.getSource(), 1.0F, pitch, random, false, 0,
                        sound.getAttenuation(), sound.getX(), sound.getY(), sound.getZ(), false));
            }
            return;
        }
        ResourceLocation own = BREATHS.get(sound.getLocation());
        // Everybody hears only the own breath.
        if (own != null && Genders.isWoman(minecraft.player.getUUID())) {
            if (breath != null) {
                event.getEngine().stop(breath);
            }
            breath = new SimpleSoundInstance(own, SoundSource.PLAYERS, 1.0F, pitch, random, false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
            LOGGER.debug("Female breath in place of {}", sound.getLocation());
            event.setSound(breath);
        }
    }

    /**
     * KeepItHealthy lets the server cough, with a message, and the client cough, with a sound, each for itself; whoever is
     * first keeps the other one quiet for a minute. So there often was a message without a sound. Now the message brings it.
     */
    @SubscribeEvent
    public static void onMessage(ClientChatReceivedEvent.System event) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !Config.FEMALE_VOICE.get() || !event.getMessage().getString().equals(COUGH_MESSAGE)
                || Util.getMillis() - lastCough < SAME_COUGH_MILLIS) {
            return;
        }
        SoundEvent cough = ForgeRegistries.SOUND_EVENTS.getValue(COUGH);
        if (cough != null) {
            LOGGER.debug("Sound for the cough in the chat");
            player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), cough, SoundSource.PLAYERS, 1.0F, 1.0F, false);
        }
    }
}
