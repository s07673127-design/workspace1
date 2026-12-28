package com.civilizations.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** What one player has done for one quest. */
public final class QuestProgress {
    public boolean active;
    /** One counter per objective of the quest. */
    private int[] progress = new int[0];
    public int completions;
    public long completedAt;
    /** Things that count only once, for example the positions of examined blocks. */
    public final Set<String> seen = new HashSet<>();

    public void start() {
        active = true;
        progress = new int[0];
        seen.clear();
    }

    public void stop() {
        active = false;
        progress = new int[0];
        seen.clear();
    }

    public int get(int objective) {
        return objective < progress.length ? progress[objective] : 0;
    }

    public void increase(int objective) {
        if (objective >= progress.length) {
            progress = Arrays.copyOf(progress, objective + 1);
        }
        progress[objective]++;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Active", active);
        tag.putIntArray("Progress", progress);
        tag.putInt("Completions", completions);
        tag.putLong("CompletedAt", completedAt);
        ListTag list = new ListTag();
        seen.forEach(value -> list.add(StringTag.valueOf(value)));
        tag.put("Seen", list);
        return tag;
    }

    static QuestProgress load(CompoundTag tag) {
        QuestProgress result = new QuestProgress();
        result.active = tag.getBoolean("Active");
        result.progress = tag.getIntArray("Progress");
        result.completions = tag.getInt("Completions");
        result.completedAt = tag.getLong("CompletedAt");
        tag.getList("Seen", Tag.TAG_STRING).forEach(value -> result.seen.add(value.getAsString()));
        return result;
    }
}
