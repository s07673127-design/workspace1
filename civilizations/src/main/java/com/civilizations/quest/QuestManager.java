package com.civilizations.quest;

import com.civilizations.Civilizations;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

/** Loads the quests of all data packs. */
public final class QuestManager extends SimpleJsonResourceReloadListener {
    private static volatile Map<ResourceLocation, Quest> quests = Map.of();

    public QuestManager() {
        super(new Gson(), "civilization_quests");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Quest> loaded = new TreeMap<>();
        files.forEach((id, json) -> {
            try {
                loaded.put(id, Quest.read(id, GsonHelper.convertToJsonObject(json, "quest")));
            } catch (RuntimeException exception) {
                Civilizations.LOGGER.error("Skipping broken quest {}", id, exception);
            }
        });
        quests = loaded;
        Civilizations.LOGGER.info("Loaded {} civilization quests", loaded.size());
    }

    public static Collection<Quest> all() {
        return quests.values();
    }

    @Nullable
    public static Quest get(ResourceLocation id) {
        return quests.get(id);
    }
}
