package com.civilizations.data;

import com.civilizations.api.Civilization;
import com.civilizations.citizen.Memory;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Everything the civilizations know about one player. */
public final class PlayerRecord {
    private final Map<ResourceLocation, Double> reputation = new LinkedHashMap<>();
    private final Map<ResourceLocation, Map<Memory, Integer>> memories = new LinkedHashMap<>();
    private final Map<ResourceLocation, QuestProgress> quests = new LinkedHashMap<>();
    /** Waiting to be sent to the player; not saved. */
    private boolean unsent = true;

    public double reputation(Civilization civilization) {
        return reputation.getOrDefault(civilization.id(), civilization.startingReputation().getAsDouble());
    }

    void setReputation(Civilization civilization, double value) {
        reputation.put(civilization.id(), Mth.clamp(value, 0.0, Civilization.MAX_REPUTATION));
        unsent = true;
    }

    public Map<Memory, Integer> memories(Civilization civilization) {
        return memories.getOrDefault(civilization.id(), Map.of());
    }

    void remember(Civilization civilization, Memory memory) {
        memories.computeIfAbsent(civilization.id(), id -> new EnumMap<>(Memory.class)).merge(memory, 1, Integer::sum);
        unsent = true;
    }

    public Map<ResourceLocation, QuestProgress> quests() {
        return quests;
    }

    public QuestProgress quest(ResourceLocation id) {
        return quests.computeIfAbsent(id, key -> new QuestProgress());
    }

    void markUnsent() {
        unsent = true;
    }

    public boolean takeUnsent() {
        boolean result = unsent;
        unsent = false;
        return result;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        CompoundTag values = new CompoundTag();
        reputation.forEach((id, value) -> values.putDouble(id.toString(), value));
        tag.put("Reputation", values);
        CompoundTag events = new CompoundTag();
        memories.forEach((id, map) -> {
            CompoundTag entry = new CompoundTag();
            map.forEach((memory, count) -> entry.putInt(memory.id(), count));
            events.put(id.toString(), entry);
        });
        tag.put("Memories", events);
        CompoundTag questTag = new CompoundTag();
        quests.forEach((id, progress) -> questTag.put(id.toString(), progress.save()));
        tag.put("Quests", questTag);
        return tag;
    }

    static PlayerRecord load(CompoundTag tag) {
        PlayerRecord record = new PlayerRecord();
        CompoundTag values = tag.getCompound("Reputation");
        for (String key : values.getAllKeys()) {
            record.reputation.put(ResourceLocation.parse(key), values.getDouble(key));
        }
        CompoundTag events = tag.getCompound("Memories");
        for (String key : events.getAllKeys()) {
            Map<Memory, Integer> map = new EnumMap<>(Memory.class);
            for (Memory memory : Memory.values()) {
                int count = events.getCompound(key).getInt(memory.id());
                if (count > 0) {
                    map.put(memory, count);
                }
            }
            record.memories.put(ResourceLocation.parse(key), map);
        }
        CompoundTag questTag = tag.getCompound("Quests");
        for (String key : questTag.getAllKeys()) {
            record.quests.put(ResourceLocation.parse(key), QuestProgress.load(questTag.getCompound(key)));
        }
        return record;
    }
}
