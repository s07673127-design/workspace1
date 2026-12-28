package com.civilizations.quest;

import com.civilizations.api.CivilizationsApi;
import com.civilizations.citizen.Gender;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.crafting.CraftingHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * A quest file, {@code data/<namespace>/civilization_quests/<name>.json}.
 *
 * @param giver              profession of the citizens that hand it out and take it back
 * @param gender             restricts it to givers of this gender, NONE for all
 * @param requires           quests that have to be completed before
 * @param cooldownMinutes    pause before a repeatable quest is offered again
 */
public record Quest(ResourceLocation id, ResourceLocation civilization, ResourceLocation giver, Gender gender,
                    int requiredReputation, List<QuestObjective> objectives, List<ItemStack> rewards, int experience,
                    double reputation, boolean repeatable, int cooldownMinutes, List<ResourceLocation> requires) {

    public Component title() {
        return Component.translatable("quest." + id.toLanguageKey().replace('/', '.') + ".title");
    }

    public Component description() {
        return Component.translatable("quest." + id.toLanguageKey().replace('/', '.') + ".description");
    }

    static Quest read(ResourceLocation id, JsonObject json) {
        ResourceLocation civilization = Objectives.id(json, "civilization");
        ResourceLocation giver = Objectives.id(json, "giver");
        if (CivilizationsApi.civilization(civilization) == null || CivilizationsApi.profession(giver) == null) {
            throw new JsonParseException("Unknown civilization or giver");
        }
        List<QuestObjective> objectives = new ArrayList<>();
        GsonHelper.getAsJsonArray(json, "objectives").forEach(element -> objectives.add(Objectives.read(element.getAsJsonObject())));
        if (objectives.isEmpty()) {
            throw new JsonParseException("A quest needs an objective");
        }
        List<ItemStack> rewards = new ArrayList<>();
        GsonHelper.getAsJsonArray(json, "rewards", new JsonArray())
                .forEach(element -> rewards.add(CraftingHelper.getItemStack(element.getAsJsonObject(), true)));
        List<ResourceLocation> requires = new ArrayList<>();
        GsonHelper.getAsJsonArray(json, "requires", new JsonArray())
                .forEach(element -> requires.add(ResourceLocation.parse(element.getAsString())));
        return new Quest(id, civilization, giver, Gender.byId(GsonHelper.getAsString(json, "gender", "none")),
                GsonHelper.getAsInt(json, "required_reputation", 0), List.copyOf(objectives), List.copyOf(rewards),
                GsonHelper.getAsInt(json, "experience", 0), GsonHelper.getAsDouble(json, "reputation", 0.0),
                GsonHelper.getAsBoolean(json, "repeatable", false), GsonHelper.getAsInt(json, "cooldown_minutes", 60),
                List.copyOf(requires));
    }
}
