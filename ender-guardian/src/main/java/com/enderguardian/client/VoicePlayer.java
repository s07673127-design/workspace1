package com.enderguardian.client;

import com.enderguardian.EnderGuardian;
import com.enderguardian.config.ClientConfig;
import com.enderguardian.network.GuardianNetwork;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Plays her recordings, shows the subtitles and moves her mouth with the loudness of the recording. */
final class VoicePlayer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation ENVELOPES = EnderGuardian.id("voice_envelopes.json");
    private static final int STEP_MILLIS = 50;
    private static final double CLOSE = 7.0;
    private static final int WIDTH = 280;

    private static Map<String, String> envelopes = Map.of();
    @Nullable
    private static GuardianNetwork.VoicePacket current;
    @Nullable
    private static SoundInstance sound;
    private static long started;

    private VoicePlayer() {
    }

    /** Follows her mouth. To the player she speaks to she is never too quiet, wherever she flies. */
    private static final class Speech extends AbstractTickableSoundInstance {
        private final int entity;
        private final boolean close;

        private Speech(SoundEvent event, int entity, boolean close) {
            super(event, SoundSource.VOICE, SoundInstance.createUnseededRandom());
            this.entity = entity;
            this.close = close;
            this.volume = 1.0F;
            follow();
        }

        private void follow() {
            Minecraft minecraft = Minecraft.getInstance();
            Entity speaker = minecraft.level == null ? null : minecraft.level.getEntity(entity);
            if (minecraft.player == null) {
                stop();
                return;
            }
            Vec3 ears = minecraft.player.getEyePosition();
            Vec3 mouth = speaker == null ? (x == 0.0 && y == 0.0 ? ears : new Vec3(x, y, z)) : speaker.position().add(0.0, 4.5, 0.0);
            if (close && mouth.distanceTo(ears) > CLOSE) {
                mouth = ears.add(mouth.subtract(ears).normalize().scale(CLOSE));
            }
            x = mouth.x;
            y = mouth.y;
            z = mouth.z;
        }

        @Override
        public void tick() {
            follow();
        }
    }

    static void play(GuardianNetwork.VoicePacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (sound != null) {
            minecraft.getSoundManager().stop(sound);
        }
        current = packet;
        started = Util.getMillis();
        sound = new Speech(SoundEvent.createVariableRangeEvent(EnderGuardian.id("voice." + packet.line())), packet.entity(), packet.close());
        minecraft.getSoundManager().play(sound);
    }

    static Component text(String line) {
        return Component.translatable("voice.enderguardian." + line);
    }

    /** How far the mouth is open, from 0 to 1. */
    static float mouth(Entity entity) {
        if (current == null || current.entity() != entity.getId()) {
            return 0.0F;
        }
        String envelope = envelopes.getOrDefault(current.line(), "");
        float position = (Util.getMillis() - started) / (float) STEP_MILLIS;
        int index = Mth.floor(position);
        if (index < 0 || index >= envelope.length()) {
            return 0.0F;
        }
        float from = envelope.charAt(index) - '0';
        float to = index + 1 < envelope.length() ? envelope.charAt(index + 1) - '0' : 0.0F;
        return Mth.lerp(position - index, from, to) / 9.0F;
    }

    static void reload(ResourceManager resources) {
        Map<String, String> read = new HashMap<>();
        resources.getResource(ENVELOPES).ifPresent(resource -> {
            try (Reader reader = resource.openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                json.keySet().forEach(line -> read.put(line, json.get(line).getAsString()));
            } catch (IOException | RuntimeException broken) {
                LOGGER.error("The mouth movement file {} is invalid", ENVELOPES, broken);
            }
        });
        envelopes = read;
    }

    static void renderSubtitles(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        GuardianNetwork.VoicePacket packet = current;
        if (packet == null || !ClientConfig.SUBTITLES.get() || minecraft.screen instanceof DialogueScreen || minecraft.screen instanceof GameScreen || minecraft.options.hideGui) {
            return;
        }
        long left = started + packet.ticks() * 50L + 900L - Util.getMillis();
        if (left <= 0) {
            current = null;
            return;
        }
        int alpha = (int) Mth.clamp(left * 255 / 500, 12, 255);
        Font font = minecraft.font;
        List<FormattedCharSequence> lines = font.split(text(packet.line()), WIDTH);
        int wide = Math.max(font.width(packet.speaker()), lines.stream().mapToInt(font::width).max().orElse(0)) + 16;
        int tall = lines.size() * 10 + 17;
        int x = (width - wide) / 2;
        // Above the hint over the hotbar, which moves up with the hearts of whoever carries the player.
        int y = height - Math.max(74, Math.max(gui.leftHeight, gui.rightHeight) + 24) - tall;
        graphics.fill(x, y, x + wide, y + tall, alpha * 5 / 8 << 24 | 0x0C0716);
        graphics.fill(x, y, x + 2, y + tall, alpha << 24 | GuardianGui.VIOLET & 0xFFFFFF);
        graphics.drawString(font, packet.speaker(), x + 8, y + 4, alpha << 24 | GuardianGui.GOLD & 0xFFFFFF);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), x + 8, y + 15 + i * 10, alpha << 24 | GuardianGui.TEXT & 0xFFFFFF);
        }
    }
}
