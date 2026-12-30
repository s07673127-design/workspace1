package com.livingvillages.village;

import com.livingvillages.config.VillageConfig;
import net.minecraft.nbt.CompoundTag;

/** The limited materials of a village, refilled once per day. */
public final class Supplies {
    private long day = -1;
    private int blocks;
    private int torches;
    private int iron;

    boolean refill(long today) {
        if (today == day) {
            return false;
        }
        day = today;
        blocks = VillageConfig.BLOCKS_PER_DAY.get();
        torches = VillageConfig.TORCHES_PER_DAY.get();
        iron = VillageConfig.IRON_PER_DAY.get();
        return true;
    }

    public int blocks() {
        return blocks;
    }

    public int torches() {
        return torches;
    }

    public int iron() {
        return iron;
    }

    public void useBlock() {
        blocks = Math.max(0, blocks - 1);
    }

    public void useTorch() {
        torches = Math.max(0, torches - 1);
    }

    public void useIron() {
        iron = Math.max(0, iron - 1);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Day", day);
        tag.putInt("Blocks", blocks);
        tag.putInt("Torches", torches);
        tag.putInt("Iron", iron);
        return tag;
    }

    void load(CompoundTag tag) {
        day = tag.contains("Day") ? tag.getLong("Day") : -1;
        blocks = tag.getInt("Blocks");
        torches = tag.getInt("Torches");
        iron = tag.getInt("Iron");
    }
}
