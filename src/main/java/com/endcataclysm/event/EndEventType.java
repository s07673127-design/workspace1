package com.endcataclysm.event;

import java.util.Locale;

/**
 * Every event the mod can run, with its default tuning. Deliberately free of Minecraft references so the
 * scheduling logic can be unit tested on its own.
 */
public enum EndEventType {
    END_FOG(0, 0.040, 120, 300),
    END_RAIN(0, 0.040, 120, 300),
    END_WIND(0, 0.040, 90, 240),
    END_AURORA(0, 0.040, 150, 360),
    END_STORM(1, 0.020, 120, 300),
    END_QUAKE(2, 0.010, 15, 40),
    SUPERNOVA(3, 0.0015, 120, 180);

    public static final int MAX_RARITY = 3;
    private static final EndEventType[] VALUES = values();

    private final int rarity;
    private final double defaultChance;
    private final int defaultMinSeconds;
    private final int defaultMaxSeconds;

    EndEventType(int rarity, double defaultChance, int defaultMinSeconds, int defaultMaxSeconds) {
        this.rarity = rarity;
        this.defaultChance = defaultChance;
        this.defaultMinSeconds = defaultMinSeconds;
        this.defaultMaxSeconds = defaultMaxSeconds;
    }

    /** 0 = common weather, {@link #MAX_RARITY} = supernova. Rarer events win when several are rolled at once. */
    public int rarity() {
        return rarity;
    }

    public double defaultChance() {
        return defaultChance;
    }

    public int defaultMinSeconds() {
        return defaultMinSeconds;
    }

    public int defaultMaxSeconds() {
        return defaultMaxSeconds;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "event.endcataclysm." + id();
    }

    /** @return the matching type, or {@code null} for an unknown id. */
    public static EndEventType byId(String id) {
        for (EndEventType type : VALUES) {
            if (type.id().equals(id)) {
                return type;
            }
        }
        return null;
    }
}
