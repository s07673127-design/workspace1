package com.livingvillages.work;

import com.livingvillages.compat.McaBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;

/**
 * Lends a villager a tool for the time of a job. What they held before is kept in their saved data, so it comes back
 * even if the world is closed in the middle of the work. The tool itself is marked and can never be dropped or kept.
 */
public final class HeldTool {
    private static final String MARK = "LivingVillagesTool";
    private static final String SAVED = "LivingVillagesHeld";

    private HeldTool() {
    }

    public static void give(Villager villager, ItemStack tool, boolean otherHand) {
        restore(villager);
        InteractionHand hand = McaBridge.toolHand(villager);
        if (otherHand) {
            hand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        }
        CompoundTag saved = new CompoundTag();
        saved.putBoolean("Main", hand == InteractionHand.MAIN_HAND);
        saved.put("Item", villager.getItemInHand(hand).save(new CompoundTag()));
        villager.getPersistentData().put(SAVED, saved);
        ItemStack lent = tool.copy();
        lent.getOrCreateTag().putBoolean(MARK, true);
        villager.setItemInHand(hand, lent);
    }

    public static void restore(Villager villager) {
        CompoundTag data = villager.getPersistentData();
        if (!data.contains(SAVED)) {
            return;
        }
        CompoundTag saved = data.getCompound(SAVED);
        data.remove(SAVED);
        InteractionHand hand = saved.getBoolean("Main") ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack before = ItemStack.of(saved.getCompound("Item"));
        if (isTool(villager.getItemInHand(hand)) || villager.getItemInHand(hand).isEmpty()) {
            villager.setItemInHand(hand, before);
        } else if (!before.isEmpty()) {
            // Something else took the hand meanwhile. The villager keeps the old item in the bag.
            ItemStack rest = villager.getInventory().addItem(before);
            if (!rest.isEmpty()) {
                villager.spawnAtLocation(rest);
            }
        }
    }

    public static boolean isTool(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(MARK);
    }
}
