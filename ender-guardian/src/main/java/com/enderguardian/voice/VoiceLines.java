package com.enderguardian.voice;

import com.enderguardian.EnderGuardian;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** What she can say: topics with alternative lines, read from {@code data/<namespace>/voice/*.json}. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class VoiceLines extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static Map<String, List<Line>> topics = Map.of();

    /** @param ticks length of the recording */
    public record Line(String id, Emotion emotion, int ticks) {
    }

    private VoiceLines() {
        super(new Gson(), "voice");
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent event) {
        event.addListener(new VoiceLines());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, List<Line>> read = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(json, "voice lines");
                for (String topic : root.keySet()) {
                    JsonArray list = GsonHelper.getAsJsonArray(root, topic);
                    List<Line> lines = new ArrayList<>();
                    for (JsonElement element : list) {
                        JsonObject line = GsonHelper.convertToJsonObject(element, topic);
                        lines.add(new Line(topic + "." + (lines.size() + 1), Emotion.valueOf(
                                GsonHelper.getAsString(line, "mood", "neutral").toUpperCase(Locale.ROOT)), GsonHelper.getAsInt(line, "ticks")));
                    }
                    read.put(topic, List.copyOf(lines));
                }
            } catch (RuntimeException broken) {
                LOGGER.error("Voice lines {} are invalid", file, broken);
            }
        });
        topics = Map.copyOf(read);
    }

    public static boolean has(String topic) {
        return topics.containsKey(topic);
    }

    /** Any line but the last one that was used. */
    @Nullable
    public static Line pick(String topic, int last, RandomSource random) {
        List<Line> lines = topics.getOrDefault(topic, List.of());
        if (lines.isEmpty()) {
            return null;
        }
        if (lines.size() == 1 || last < 0 || last >= lines.size()) {
            return lines.get(random.nextInt(lines.size()));
        }
        int choice = random.nextInt(lines.size() - 1);
        return lines.get(choice >= last ? choice + 1 : choice);
    }

    public static int indexOf(String topic, Line line) {
        return topics.getOrDefault(topic, List.of()).indexOf(line);
    }
}
