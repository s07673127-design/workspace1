package com.enderguardian.entity;

import net.minecraft.util.Mth;

/** Timing of a meal from the hand, shared by the server, which takes the food, and the client, which moves her head. */
public final class Tasting {
    /** She lowers her head to the hand and opens her mouth; here it closes. */
    public static final int BITE = 32;
    public static final int OFFER = 40;

    private Tasting() {
    }

    public static int length(DragonAction reaction) {
        return switch (reaction) {
            case DELIGHT -> 100;
            case CHEW -> 90;
            case SAVOUR -> 80;
            case GULP -> 64;
            default -> 56;
        };
    }

    /** How far her mouth is open while she takes something, from 0 to 1. */
    public static float gape(float time) {
        return time < BITE ? Mth.clamp((time - 10.0F) / 14.0F, 0.0F, 1.0F) : Mth.clamp(1.0F - (time - BITE) / 3.0F, 0.0F, 1.0F);
    }

    /** Way of what she swallows along her neck: 0 at the head, 1 in the chest. */
    public static float swallow(float time) {
        return (time - 20.0F) / 22.0F;
    }
}
