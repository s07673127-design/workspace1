package com.civilizations.trade;

import com.civilizations.api.CivilizationsApi;
import com.civilizations.api.Profession;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Gender;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.crafting.CraftingHelper;

import java.util.HashSet;
import java.util.Set;

/**
 * One exchange of a trade file.
 *
 * @param reputation  lowest reputation at which it can be used
 * @param professions who offers it, empty for everybody
 * @param gender      which gender specialises in it, NONE for all
 * @param uses        how often it can be used until the citizen restocks
 */
public record TradeOffer(String id, ItemStack cost, ItemStack secondCost, ItemStack result, int reputation,
                         Set<ResourceLocation> professions, Gender gender, int uses) {

    static TradeOffer read(String id, JsonObject json) {
        Set<ResourceLocation> professions = new HashSet<>();
        GsonHelper.getAsJsonArray(json, "professions", new JsonArray()).forEach(element -> {
            Profession profession = CivilizationsApi.profession(ResourceLocation.parse(element.getAsString()));
            if (profession == null) {
                throw new JsonParseException("Unknown profession " + element);
            }
            professions.add(profession.id());
        });
        return new TradeOffer(id, stack(json, "cost"), json.has("second_cost") ? stack(json, "second_cost") : ItemStack.EMPTY,
                stack(json, "result"), GsonHelper.getAsInt(json, "reputation", 0), Set.copyOf(professions),
                Gender.byId(GsonHelper.getAsString(json, "gender", "none")),
                Math.max(1, GsonHelper.getAsInt(json, "uses", 8)));
    }

    private static ItemStack stack(JsonObject json, String key) {
        return CraftingHelper.getItemStack(GsonHelper.getAsJsonObject(json, key), true);
    }

    boolean isOfferedBy(Citizen citizen) {
        return citizen.profession() != null
                && (professions.isEmpty() || professions.contains(citizen.profession().id()))
                && (gender == Gender.NONE || citizen.gender() == Gender.NONE || gender == citizen.gender());
    }

    void write(FriendlyByteBuf buf) {
        buf.writeItem(cost);
        buf.writeItem(secondCost);
        buf.writeItem(result);
        buf.writeVarInt(reputation);
        buf.writeVarInt(uses);
    }

    /** Clients only need what they show. */
    static TradeOffer read(FriendlyByteBuf buf) {
        return new TradeOffer("", buf.readItem(), buf.readItem(), buf.readItem(), buf.readVarInt(), Set.of(), Gender.NONE,
                buf.readVarInt());
    }
}
