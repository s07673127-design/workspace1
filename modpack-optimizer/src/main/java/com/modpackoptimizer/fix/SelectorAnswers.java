package com.modpackoptimizer.fix;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * A command with {@code @e[nbt={HurtTime:1s}]} saves each entity completely, with inventory, memories and everything,
 * only to look at one number. Datapacks do that many times a tick. The two things they ask for most are looked up
 * directly here; the entity is only saved when these already fit.
 */
public final class SelectorAnswers {
    /** Whether the saved entity certainly lacks something that was asked for. */
    public static boolean differs(CompoundTag wanted, Entity entity) {
        if (entity instanceof LivingEntity living) {
            Tag hurt = wanted.get("HurtTime");
            return hurt != null && !(hurt instanceof ShortTag number && number.getAsShort() == (short) living.hurtTime);
        }
        if (entity instanceof ItemEntity item && wanted.get("Item") instanceof CompoundTag stack
                && stack.get("tag") instanceof CompoundTag tag) {
            return !NbtUtils.compareNbt(tag, item.getItem().getTag(), true);
        }
        return false;
    }

    private SelectorAnswers() {}
}
