package com.enderguardian.voice;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.world.DragonManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Decides which recording is played for whom. Lines never overlap; important ones interrupt remarks. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class Voice {
    private static final double HEARING_DISTANCE = 40.0;
    private static final int PAUSE = 12;

    /** What a player hears at the moment and what is still to be said to them. */
    private static final class Channel {
        private long until;
        private final Deque<String> waiting = new ArrayDeque<>();
    }

    private static final Map<UUID, Channel> CHANNELS = new HashMap<>();

    private Voice() {
    }

    public static Component speaker(PlayerRecord record) {
        return Component.translatable(record.hasFlag(PlayerRecord.KNOWS_NAME) ? "name.enderguardian.veyra"
                : "entity.enderguardian.guardian_dragon");
    }

    private static Channel channel(ServerPlayer player) {
        return CHANNELS.computeIfAbsent(player.getUUID(), id -> new Channel());
    }

    public static boolean isSpeakingTo(ServerPlayer player) {
        Channel channel = CHANNELS.get(player.getUUID());
        return channel != null && (channel.until > player.level().getGameTime() || !channel.waiting.isEmpty());
    }

    /** Said at once, even if she has to interrupt herself. */
    @Nullable
    public static VoiceLines.Line say(ServerPlayer player, String topic) {
        channel(player).waiting.clear();
        return speak(player, topic, DragonManager.dragonFor(player));
    }

    /** Said by another body, the one of the boss fight. */
    public static void sayFrom(Entity speaker, ServerPlayer player, String topic) {
        channel(player).waiting.clear();
        speak(player, topic, speaker);
    }

    /** Said as soon as she has finished the current sentence. */
    public static void queue(ServerPlayer player, String topic) {
        channel(player).waiting.add(topic);
    }

    /** A remark that is dropped if she is busy or said something like it recently. */
    public static boolean remark(ServerPlayer player, String topic, int seconds) {
        if (isSpeakingTo(player) || DialogueService.isTalking(player) || !VoiceLines.has(topic)
                || !GuardianData.of(player).tryCooldown("voice." + topic, player.level().getGameTime(), seconds)) {
            return false;
        }
        say(player, topic);
        return true;
    }

    /** A warning: it interrupts everything, but is not repeated all the time. */
    public static boolean warn(ServerPlayer player, String topic, int seconds) {
        if (!GuardianData.of(player).tryCooldown("voice." + topic, player.level().getGameTime(), seconds)) {
            return false;
        }
        say(player, topic);
        return true;
    }

    @Nullable
    private static VoiceLines.Line speak(ServerPlayer player, String topic, @Nullable Entity speaker) {
        PlayerRecord record = GuardianData.of(player);
        VoiceLines.Line line = VoiceLines.pick(topic, record.lastLine(topic), player.getRandom());
        if (line == null) {
            return null;
        }
        record.setLastLine(topic, VoiceLines.indexOf(topic, line));
        GuardianData.changed(player);
        channel(player).until = player.level().getGameTime() + line.ticks() + PAUSE;
        GuardianNetwork.sendVoice(player, speaker, speaker(record), line, true);
        if (speaker == null) {
            return line;
        }
        for (ServerPlayer other : player.serverLevel().players()) {
            if (other != player && other.distanceTo(speaker) < HEARING_DISTANCE && !isSpeakingTo(other) && !DialogueService.isTalking(other)) {
                GuardianNetwork.sendVoice(other, speaker, speaker(GuardianData.of(other)), line, false);
            }
        }
        if (speaker instanceof GuardianDragon dragon) {
            dragon.feel(line.emotion() == Emotion.NEUTRAL ? dragon.mood() : line.emotion(), line.ticks() + 30);
            dragon.lookAtFor(player, line.ticks() + 30);
        }
        return line;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            Channel channel = CHANNELS.get(player.getUUID());
            if (channel != null && !channel.waiting.isEmpty() && channel.until <= player.level().getGameTime()) {
                speak(player, channel.waiting.poll(), DragonManager.dragonFor(player));
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CHANNELS.remove(event.getEntity().getUUID());
    }
}
