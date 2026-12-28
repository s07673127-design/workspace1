package com.realisticlife.clothing;

import com.realisticlife.config.CommonConfig;
import com.realisticlife.toilet.ToiletNeed;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** The two independent contamination counters, stored in the item itself so that they survive every transfer. */
public final class Contamination {
    public static final int CLEAN = 1;
    public static final int RUINED = 5;
    private static final String TAG = "Contamination";

    private Contamination() {
    }

    public static int count(ItemStack stack, ToiletNeed need) {
        CompoundTag tag = stack.getTagElement(TAG);
        return tag == null ? 0 : tag.getInt(need.id());
    }

    public static int limit(ToiletNeed need) {
        return CommonConfig.need(need).contaminationLimit().get();
    }

    public static void add(ItemStack stack, ToiletNeed need) {
        int value = Math.min(limit(need), count(stack, need) + 1);
        stack.getOrCreateTagElement(TAG).putInt(need.id(), value);
    }

    public static void clean(ItemStack stack) {
        stack.removeTagKey(TAG);
    }

    public static boolean isDirty(ItemStack stack) {
        return stack.getTagElement(TAG) != null;
    }

    public static int stage(ItemStack stack) {
        return stage(count(stack, ToiletNeed.URINATION), limit(ToiletNeed.URINATION),
                count(stack, ToiletNeed.DEFECATION), limit(ToiletNeed.DEFECATION));
    }

    public static boolean isRuined(ItemStack stack) {
        return stage(stack) >= RUINED;
    }

    /**
     * The dirtier counter decides, so each of them reaches the last stage exactly at its own limit. Any contamination at
     * all is at least stage 2.
     */
    static int stage(int urination, int urinationLimit, int defecation, int defecationLimit) {
        double share = Math.max((double) urination / urinationLimit, (double) defecation / defecationLimit);
        if (share <= 0.0) {
            return CLEAN;
        }
        return share >= 1.0 ? RUINED : Math.max(2, 1 + (int) Math.floor(share * 4.0));
    }
}
