package com.civilizations.quest;

import com.civilizations.Civilizations;
import com.civilizations.api.Profession;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** The objective types that quest files can use. */
public final class Objectives {
    private static final Map<ResourceLocation, Function<JsonObject, QuestObjective>> TYPES = new ConcurrentHashMap<>();

    private Objectives() {
    }

    public static void register(ResourceLocation type, Function<JsonObject, QuestObjective> reader) {
        if (TYPES.putIfAbsent(type, reader) != null) {
            throw new IllegalArgumentException("Duplicate quest objective " + type);
        }
    }

    public static void registerBuiltin() {
        register(Civilizations.id("deliver"), json -> new Deliver(entry(json, "item", ForgeRegistries.ITEMS), count(json)));
        register(Civilizations.id("find_block"), json -> new FindBlock(entry(json, "block", ForgeRegistries.BLOCKS), count(json)));
        register(Civilizations.id("explore"), json -> new Explore(ResourceKey.create(Registries.STRUCTURE,
                id(json, "structure")), count(json)));
        register(Civilizations.id("kill"), json -> new Kill(entry(json, "entity", ForgeRegistries.ENTITY_TYPES), count(json)));
        register(Civilizations.id("visit"), json -> new Visit(id(json, "profession"), count(json)));
        register(Civilizations.id("win_duels"), json -> new WinDuels(count(json)));
        register(Civilizations.id("free_captives"), json -> new FreeCaptives(count(json)));
    }

    static QuestObjective read(JsonObject json) {
        Function<JsonObject, QuestObjective> reader = TYPES.get(id(json, "type"));
        if (reader == null) {
            throw new JsonParseException("Unknown quest objective " + id(json, "type"));
        }
        return reader.apply(json);
    }

    private static int count(JsonObject json) {
        return GsonHelper.getAsInt(json, "count", 1);
    }

    static ResourceLocation id(JsonObject json, String key) {
        return ResourceLocation.parse(GsonHelper.getAsString(json, key));
    }

    private static <T> T entry(JsonObject json, String key, IForgeRegistry<T> registry) {
        ResourceLocation id = id(json, key);
        T value = registry.containsKey(id) ? registry.getValue(id) : null;
        if (value == null) {
            throw new JsonParseException("Unknown " + key + " " + id);
        }
        return value;
    }

    private static Component text(String type, Object what) {
        return Component.translatable("objective.civilizations." + type, what);
    }

    /** Bring items. Items with special data, for example named or enchanted ones, are never taken. */
    public static final class Deliver extends QuestObjective {
        private final Item item;

        Deliver(Item item, int count) {
            super(count);
            this.item = item;
        }

        @Override
        public Component description() {
            return text("deliver", item.getDescription());
        }

        @Override
        public int progress(ServerPlayer player, int counted) {
            return Math.min(count(), player.getInventory().items.stream()
                    .filter(stack -> stack.is(item) && !stack.hasTag()).mapToInt(stack -> stack.getCount()).sum());
        }

        @Override
        public void handIn(ServerPlayer player) {
            int[] left = {count()};
            player.getInventory().items.stream().filter(stack -> stack.is(item) && !stack.hasTag()).forEach(stack -> {
                int taken = Math.min(left[0], stack.getCount());
                stack.shrink(taken);
                left[0] -= taken;
            });
        }
    }

    /** Examine (right click) different blocks of a kind. */
    public static final class FindBlock extends QuestObjective {
        final Block block;

        FindBlock(Block block, int count) {
            super(count);
            this.block = block;
        }

        @Override
        public Component description() {
            return text("find_block", block.getName());
        }
    }

    /** Enter different structures of a kind. */
    public static final class Explore extends QuestObjective {
        final ResourceKey<Structure> structure;

        Explore(ResourceKey<Structure> structure, int count) {
            super(count);
            this.structure = structure;
        }

        @Override
        public Component description() {
            return text("explore", Component.translatable("structure." + structure.location().toLanguageKey()));
        }
    }

    public static final class Kill extends QuestObjective {
        final EntityType<?> type;

        Kill(EntityType<?> type, int count) {
            super(count);
            this.type = type;
        }

        @Override
        public Component description() {
            return text("kill", type.getDescription());
        }
    }

    /** Speak with different citizens of a profession. */
    public static final class Visit extends QuestObjective {
        private final ResourceLocation profession;

        Visit(ResourceLocation profession, int count) {
            super(count);
            this.profession = profession;
        }

        public boolean isFor(@Nullable Profession other) {
            return other != null && profession.equals(other.id());
        }

        @Override
        public Component description() {
            return text("visit", Component.translatable("profession." + profession.toLanguageKey()));
        }
    }

    public static final class WinDuels extends QuestObjective {
        WinDuels(int count) {
            super(count);
        }

        @Override
        public Component description() {
            return Component.translatable("objective.civilizations.win_duels");
        }
    }

    public static final class FreeCaptives extends QuestObjective {
        FreeCaptives(int count) {
            super(count);
        }

        @Override
        public Component description() {
            return Component.translatable("objective.civilizations.free_captives");
        }
    }
}
