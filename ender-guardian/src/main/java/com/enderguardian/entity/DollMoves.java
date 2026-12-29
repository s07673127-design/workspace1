package com.enderguardian.entity;

import net.minecraft.util.Mth;

/** How she moves a doll, shared by the place of the player and the pose of her front limbs. */
public final class DollMoves {
    private DollMoves() {
    }

    /** From -1, left, to 1, right. */
    public static float swing(float ticks) {
        return Mth.sin(ticks * 0.17F);
    }

    /** From 0, in her claws, to 1, at the highest point. */
    public static float toss(float ticks) {
        float way = Mth.sin(ticks * 0.14F);
        return way * way;
    }
}
