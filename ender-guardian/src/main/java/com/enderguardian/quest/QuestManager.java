package com.enderguardian.quest;

import com.enderguardian.EnderGuardian;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class QuestManager extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static Map<ResourceLocation, Quest> quests = Map.of();

    private QuestManager() {
        super(new Gson(), "enderguardian_quests");
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent event) {
        event.addListener(new QuestManager());
    }

    /** Other mods use a folder with this name too, so only the namespace of this mod is read. Data packs can add files to it. */
    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Quest> read = new TreeMap<>();
        files.forEach((id, json) -> {
            if (!id.getNamespace().equals(EnderGuardian.MOD_ID)) {
                return;
            }
            try {
                read.put(id, Quest.read(id, GsonHelper.convertToJsonObject(json, "quest")));
            } catch (RuntimeException broken) {
                LOGGER.error("Quest {} is invalid", id, broken);
            }
        });
        quests = read;
    }

    public static Collection<Quest> all() {
        return quests.values();
    }

    @Nullable
    public static Quest get(ResourceLocation id) {
        return quests.get(id);
    }
}
