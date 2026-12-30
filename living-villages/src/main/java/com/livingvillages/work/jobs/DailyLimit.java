package com.livingvillages.work.jobs;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;

/** Counts what one villager used today. Saved with the villager, so leaving the world does not refill it. */
final class DailyLimit {
    private DailyLimit() {
    }

    static int used(Villager villager, ServerLevel level, String key) {
        CompoundTag tag = villager.getPersistentData().getCompound("LivingVillages" + key);
        return tag.contains("Day") && tag.getLong("Day") == level.getDayTime() / 24000L ? tag.getInt("Used") : 0;
    }

    static void use(Villager villager, ServerLevel level, String key) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Used", used(villager, level, key) + 1);
        tag.putLong("Day", level.getDayTime() / 24000L);
        villager.getPersistentData().put("LivingVillages" + key, tag);
    }
}
