package com.enderguardian.quest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/** Read from {@code data/<namespace>/enderguardian_quests/<name>.json}. Her sentences are the voice topics q_name_give and q_name_done. */
public record Quest(ResourceLocation id, int level, int trust, String category, boolean repeatable, List<ResourceLocation> requires,
                    Objective objective, List<ItemStack> items, int experience) {
    static Quest read(ResourceLocation id, JsonObject json) {
        List<ResourceLocation> requires = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "requires", new JsonArray())) {
            String name = GsonHelper.convertToString(element, "requires");
            requires.add(name.contains(":") ? ResourceLocation.parse(name) : id.withPath(name));
        }
        JsonObject rewards = GsonHelper.getAsJsonObject(json, "rewards", new JsonObject());
        List<ItemStack> items = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(rewards, "items", new JsonArray())) {
            JsonObject item = GsonHelper.convertToJsonObject(element, "item");
            ItemStack stack = new ItemStack(Objective.entry(item, "item", ForgeRegistries.ITEMS), GsonHelper.getAsInt(item, "count", 1));
            if (item.has("nbt")) {
                try {
                    stack.setTag(TagParser.parseTag(GsonHelper.getAsString(item, "nbt")));
                } catch (CommandSyntaxException broken) {
                    throw new JsonParseException("Invalid nbt of a reward", broken);
                }
            }
            items.add(stack);
        }
        return new Quest(id, GsonHelper.getAsInt(json, "level"), GsonHelper.getAsInt(json, "trust"), GsonHelper.getAsString(json, "category"),
                GsonHelper.getAsBoolean(json, "repeatable", false), List.copyOf(requires),
                Objective.read(GsonHelper.getAsJsonObject(json, "objective")), List.copyOf(items), GsonHelper.getAsInt(rewards, "experience", 0));
    }

    private String key() {
        return "quest." + id.getNamespace() + "." + id.getPath();
    }

    public Component title() {
        return Component.translatable(key());
    }

    public Component goal() {
        return Component.translatable(key() + ".goal");
    }

    public Component rewardText() {
        MutableComponent text = Component.translatable("gui.enderguardian.reward_trust", trust);
        for (ItemStack stack : items) {
            text.append(", ").append(stack.getCount() > 1 ? Component.literal(stack.getCount() + "x ").append(stack.getHoverName()) : stack.getHoverName());
        }
        return text;
    }
}
