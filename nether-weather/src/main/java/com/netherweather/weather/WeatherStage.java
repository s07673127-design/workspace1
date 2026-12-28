package com.netherweather.weather;

import java.util.Locale;

/** Stages of the weather cycle and the intensity each of them settles at. */
public enum WeatherStage {
    CLEAR(0.0F),
    LIGHT(0.3F),
    BUILDING(1.0F),
    STORM(1.0F),
    WEAKENING(0.3F);

    /** Intensity of light weather; everything above belongs to a storm. */
    public static final float LIGHT_LEVEL = 0.3F;

    private final float target;

    WeatherStage(float target) {
        this.target = target;
    }

    public float target() {
        return target;
    }

    /** Stages that spend their whole duration moving from one intensity to the next. */
    public boolean isTransition() {
        return this == BUILDING || this == WEAKENING;
    }

    /**
     * @param stormChance chance that light weather grows into a storm instead of clearing up
     * @param roll        random value in [0, 1)
     */
    public WeatherStage next(double stormChance, double roll) {
        return switch (this) {
            case CLEAR -> LIGHT;
            case LIGHT -> roll < stormChance ? BUILDING : CLEAR;
            case BUILDING -> STORM;
            case STORM -> WEAKENING;
            case WEAKENING -> roll < 0.5 ? LIGHT : CLEAR;
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
