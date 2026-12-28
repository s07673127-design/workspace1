package com.enderguardian.trust;

import net.minecraft.network.chat.Component;

public enum TrustLevel {
    STRANGER(0), ACQUAINTANCE(15), TRUSTED(35), ALLY(60), GUARDIAN(90);

    public static final int MAX = 100;
    private final int start;

    TrustLevel(int start) {
        this.start = start;
    }

    public int start() {
        return start;
    }

    public boolean atLeast(TrustLevel other) {
        return ordinal() >= other.ordinal();
    }

    public Component title() {
        return Component.translatable("level.enderguardian." + ordinal());
    }

    public static TrustLevel of(int points) {
        TrustLevel result = STRANGER;
        for (TrustLevel level : values()) {
            if (points >= level.start) {
                result = level;
            }
        }
        return result;
    }
}
