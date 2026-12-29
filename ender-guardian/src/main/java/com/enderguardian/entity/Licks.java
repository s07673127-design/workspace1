package com.enderguardian.entity;

import net.minecraft.util.Mth;

/** Timing of the healing scene, shared by the server, which heals, and the client, which moves her head. */
public final class Licks {
    /** She looks first, then she licks, then she looks again. */
    public static final int FIRST = 30;
    public static final int INTERVAL = 30;
    private static final int STROKE = 24;
    private static final int LAST_LOOK = 16;

    private Licks() {
    }

    public static int count(DragonAction action) {
        return action == DragonAction.HEAL ? 3 : action == DragonAction.LICK || action == DragonAction.PLAY_LICK ? 1 : 0;
    }

    public static int length(DragonAction action) {
        return FIRST + INTERVAL * count(action) + LAST_LOOK;
    }

    /** 0: from the chin to the forehead, 1: over the cheek, 2: over the top of the head. */
    public static int index(float time) {
        return Mth.clamp(Mth.floor((time - FIRST) / INTERVAL), 0, 2);
    }

    /** Way of the current stroke from 0 to 1. Outside a stroke 0. */
    public static float stroke(DragonAction action, float time) {
        float since = time - FIRST - index(time) * INTERVAL;
        boolean licking = time >= FIRST && time < FIRST + INTERVAL * count(action);
        return licking && since < STROKE ? since / STROKE : 0.0F;
    }

    /** The moment in the middle of a stroke, when the health returns. */
    public static boolean touches(DragonAction action, int time) {
        int since = time - FIRST;
        return since >= 0 && since < INTERVAL * count(action) && since % INTERVAL == STROKE / 2;
    }
}
