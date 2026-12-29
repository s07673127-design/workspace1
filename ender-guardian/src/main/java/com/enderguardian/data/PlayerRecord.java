package com.enderguardian.data;

import com.enderguardian.trust.TrustLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The relationship between the dragon and one player. */
public final class PlayerRecord {
    /** The player has answered her first question. */
    public static final String MET = "met";
    /** The player fought her once. */
    public static final String FOUGHT = "fought";
    public static final String KNOWS_NAME = "name";
    public static final String ESCORT = "escort";
    /** She was told to wait where she is. */
    public static final String STAY = "stay";
    /** She was told to sit down; always together with {@link #STAY}. */
    public static final String SEATED = "seated";
    /** The player died since the last greeting. */
    public static final String DIED = "died";
    public static final String RESCUED = "rescued";
    /** The player hurt her during the peace. */
    public static final String GRUDGE = "grudge";
    /** Her question was already heard once. */
    public static final String ASKED = "asked";

    /** She has demanded a nap or played with the player before; the first time has to wait a little. */
    public static final String RESTS = "rests";
    public static final String PLAYS = "plays";

    private int trust;
    private int flown;
    private final Set<String> flags = new LinkedHashSet<>();
    private final Map<ResourceLocation, QuestProgress> quests = new LinkedHashMap<>();
    private final Set<ResourceLocation> completed = new LinkedHashSet<>();
    private final Set<Long> memories = new LinkedHashSet<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<String, Integer> lastLines = new HashMap<>();
    private final Set<String> seen = new HashSet<>();

    public int trust() {
        return trust;
    }

    /** @return the actual change */
    public int setTrust(int value) {
        int before = trust;
        trust = Mth.clamp(value, 0, TrustLevel.MAX);
        return trust - before;
    }

    /** Ticks in the air on her back since she slept the last time. */
    public int flown() {
        return flown;
    }

    public int fly() {
        return ++flown;
    }

    public void setFlown(int ticks) {
        flown = ticks;
    }

    public void refresh() {
        flown = 0;
    }

    public TrustLevel level() {
        return TrustLevel.of(trust);
    }

    public boolean hasFlag(String flag) {
        return flags.contains(flag);
    }

    public boolean setFlag(String flag) {
        return flags.add(flag);
    }

    public boolean clearFlag(String flag) {
        return flags.remove(flag);
    }

    /** She was killed and is reborn: she asks again, but she remembers. */
    public void meetAgain() {
        clearFlag(MET);
        clearFlag(ASKED);
        clearFlag(ESCORT);
        quests.clear();
    }

    public Map<ResourceLocation, QuestProgress> quests() {
        return quests;
    }

    public Set<ResourceLocation> completed() {
        return completed;
    }

    public int memories() {
        return memories.size();
    }

    public boolean wake(BlockPos stone) {
        return memories.add(stone.asLong());
    }

    /** Places she has already spoken about with this player. */
    public boolean discover(String place) {
        return seen.add(place);
    }

    public boolean isReady(String key, long now) {
        return cooldowns.getOrDefault(key, Long.MIN_VALUE) <= now;
    }

    public void startCooldown(String key, long now, int seconds) {
        cooldowns.values().removeIf(end -> end <= now);
        cooldowns.put(key, now + seconds * 20L);
    }

    /** @return true at most once in the given time */
    public boolean tryCooldown(String key, long now, int seconds) {
        if (!isReady(key, now)) {
            return false;
        }
        startCooldown(key, now, seconds);
        return true;
    }

    public int lastLine(String topic) {
        return lastLines.getOrDefault(topic, -1);
    }

    public void setLastLine(String topic, int line) {
        lastLines.put(topic, line);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Trust", trust);
        tag.putInt("Flown", flown);
        tag.put("Flags", strings(flags));
        tag.put("Seen", strings(seen));
        ListTag done = new ListTag();
        completed.forEach(id -> done.add(StringTag.valueOf(id.toString())));
        tag.put("Completed", done);
        CompoundTag active = new CompoundTag();
        quests.forEach((id, progress) -> active.put(id.toString(), progress.save()));
        tag.put("Quests", active);
        tag.put("Memories", new LongArrayTag(new ArrayList<>(memories)));
        CompoundTag times = new CompoundTag();
        cooldowns.forEach(times::putLong);
        tag.put("Cooldowns", times);
        CompoundTag lines = new CompoundTag();
        lastLines.forEach(lines::putInt);
        tag.put("LastLines", lines);
        return tag;
    }

    static PlayerRecord load(CompoundTag tag) {
        PlayerRecord record = new PlayerRecord();
        record.setTrust(tag.getInt("Trust"));
        record.flown = tag.getInt("Flown");
        record.flags.addAll(strings(tag, "Flags"));
        record.seen.addAll(strings(tag, "Seen"));
        strings(tag, "Completed").forEach(id -> record.completed.add(ResourceLocation.parse(id)));
        CompoundTag active = tag.getCompound("Quests");
        for (String id : active.getAllKeys()) {
            record.quests.put(ResourceLocation.parse(id), QuestProgress.load(active.getCompound(id)));
        }
        for (long stone : tag.getLongArray("Memories")) {
            record.memories.add(stone);
        }
        CompoundTag times = tag.getCompound("Cooldowns");
        times.getAllKeys().forEach(key -> record.cooldowns.put(key, times.getLong(key)));
        CompoundTag lines = tag.getCompound("LastLines");
        lines.getAllKeys().forEach(key -> record.lastLines.put(key, lines.getInt(key)));
        return record;
    }

    private static ListTag strings(Iterable<String> values) {
        ListTag list = new ListTag();
        values.forEach(value -> list.add(StringTag.valueOf(value)));
        return list;
    }

    private static List<String> strings(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_LIST) ? tag.getList(key, Tag.TAG_STRING).stream().map(Tag::getAsString).toList()
                : Collections.emptyList();
    }
}
