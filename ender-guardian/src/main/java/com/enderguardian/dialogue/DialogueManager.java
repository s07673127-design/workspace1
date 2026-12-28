package com.enderguardian.dialogue;

import com.enderguardian.EnderGuardian;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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

import java.util.HashMap;
import java.util.Map;

/** All conversation steps of all data packs. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class DialogueManager extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static Map<String, DialogueNode> nodes = Map.of();

    private DialogueManager() {
        super(new Gson(), "dialogue");
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent event) {
        event.addListener(new DialogueManager());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, DialogueNode> read = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(json, "dialogue");
                for (String name : root.keySet()) {
                    read.put(name, DialogueNode.read(GsonHelper.getAsJsonObject(root, name)));
                }
            } catch (RuntimeException broken) {
                LOGGER.error("Dialogue {} is invalid", file, broken);
            }
        });
        nodes = Map.copyOf(read);
    }

    @Nullable
    public static DialogueNode node(String name) {
        return nodes.get(name);
    }
}
