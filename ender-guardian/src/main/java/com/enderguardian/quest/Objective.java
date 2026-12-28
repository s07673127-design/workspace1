package com.enderguardian.quest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** What a quest asks for. A new kind needs a record here and its rule in {@link QuestService}. */
public sealed interface Objective {
    /** How much has to be reached. */
    int count();

    /** Stand at the fountain of the main island. */
    record Heart() implements Objective {
        @Override
        public int count() {
            return 1;
        }
    }

    /** Reach a horizontal distance from the middle of the End. */
    record Travel(int distance) implements Objective {
        @Override
        public int count() {
            return 1;
        }
    }

    record Visit(ResourceKey<Structure> structure) implements Objective {
        @Override
        public int count() {
            return 1;
        }
    }

    /** Seconds near peaceful Endermen. */
    record Calm(int count) implements Objective {
    }

    record Deliver(Predicate<ItemStack> item, int count) implements Objective {
    }

    record Kill(EntityType<?> entity, int count) implements Objective {
    }

    /** Memory Stones the player has woken in total. */
    record Memory(int count) implements Objective {
    }

    record Defend(List<List<Group>> waves) implements Objective {
        @Override
        public int count() {
            return waves.size();
        }
    }

    /**
     * @param size   for phantoms, 0 is the usual one
     * @param health 0 is the usual one
     * @param name   translation key or empty
     */
    record Group(EntityType<?> entity, int count, int size, int health, String name) {
    }

    static Objective read(JsonObject json) {
        String type = GsonHelper.getAsString(json, "type");
        int count = GsonHelper.getAsInt(json, "count", 1);
        return switch (type) {
            case "heart" -> new Heart();
            case "travel" -> new Travel(GsonHelper.getAsInt(json, "distance"));
            case "structure" -> new Visit(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(GsonHelper.getAsString(json, "structure"))));
            case "calm" -> new Calm(count);
            case "deliver" -> new Deliver(item(json), count);
            case "kill" -> new Kill(entry(json, "entity", ForgeRegistries.ENTITY_TYPES), count);
            case "memory" -> new Memory(count);
            case "defend" -> new Defend(waves(GsonHelper.getAsJsonArray(json, "waves")));
            default -> throw new JsonParseException("Unknown quest objective " + type);
        };
    }

    private static Predicate<ItemStack> item(JsonObject json) {
        if (json.has("tag")) {
            TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(GsonHelper.getAsString(json, "tag")));
            return stack -> stack.is(tag);
        }
        Item item = entry(json, "item", ForgeRegistries.ITEMS);
        return stack -> stack.is(item);
    }

    private static List<List<Group>> waves(JsonArray json) {
        List<List<Group>> waves = new ArrayList<>();
        for (JsonElement wave : json) {
            List<Group> groups = new ArrayList<>();
            for (JsonElement element : GsonHelper.convertToJsonArray(wave, "wave")) {
                JsonObject group = GsonHelper.convertToJsonObject(element, "group");
                groups.add(new Group(entry(group, "entity", ForgeRegistries.ENTITY_TYPES), GsonHelper.getAsInt(group, "count"),
                        GsonHelper.getAsInt(group, "size", 0), GsonHelper.getAsInt(group, "health", 0), GsonHelper.getAsString(group, "name", "")));
            }
            waves.add(List.copyOf(groups));
        }
        return List.copyOf(waves);
    }

    static <T> T entry(JsonObject json, String key, IForgeRegistry<T> registry) {
        ResourceLocation id = ResourceLocation.parse(GsonHelper.getAsString(json, key));
        T value = registry.containsKey(id) ? registry.getValue(id) : null;
        if (value == null) {
            throw new JsonParseException("Unknown " + key + " " + id);
        }
        return value;
    }
}
