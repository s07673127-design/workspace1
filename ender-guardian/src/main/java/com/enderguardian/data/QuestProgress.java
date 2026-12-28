package com.enderguardian.data;

import net.minecraft.nbt.CompoundTag;

public final class QuestProgress {
    /** Counted things, or finished waves. */
    public int value;
    /** Creatures of the running wave that are still to be defeated, 0 between two waves. */
    public int left;
    /** The player was told that this quest is done. */
    public boolean announced;

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Value", value);
        tag.putInt("Left", left);
        tag.putBoolean("Announced", announced);
        return tag;
    }

    static QuestProgress load(CompoundTag tag) {
        QuestProgress progress = new QuestProgress();
        progress.value = tag.getInt("Value");
        progress.left = tag.getInt("Left");
        progress.announced = tag.getBoolean("Announced");
        return progress;
    }
}
