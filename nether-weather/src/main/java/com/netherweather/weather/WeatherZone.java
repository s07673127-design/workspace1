package com.netherweather.weather;

import java.util.Locale;

/** A group of biomes sharing one weather. Free of Minecraft types to keep the simulation unit testable. */
public enum WeatherZone {
    //      storm chance, clear s,   light s,   build, storm s,   wind: calm, storm, gust, turning, turbulence, flashes, vortices
    EMBER(new Climate(0.55, 180, 420, 150, 330, 50, 110, 240), new Wind(0.030F, 0.26F, 0.34F, 0.9F, 1.0F), 0.40F, 0.55F),
    CRIMSON(new Climate(0.45, 200, 480, 180, 420, 70, 130, 280), new Wind(0.014F, 0.15F, 0.20F, 1.2F, 1.3F), 0.22F, 0.60F),
    WARPED(new Climate(0.50, 160, 420, 160, 380, 60, 110, 260), new Wind(0.020F, 0.18F, 0.26F, 3.4F, 2.2F), 0.45F, 0.75F),
    SOUL(new Climate(0.60, 140, 340, 160, 320, 45, 120, 300), new Wind(0.045F, 0.34F, 0.40F, 0.5F, 0.7F), 0.65F, 0.45F),
    ASH(new Climate(0.65, 120, 300, 140, 300, 55, 140, 320), new Wind(0.040F, 0.40F, 0.55F, 0.7F, 0.9F), 0.60F, 0.65F);

    private static final WeatherZone[] VALUES = values();
    public static final int COUNT = VALUES.length;

    private final Climate climate;
    private final Wind wind;
    private final float flashChance;
    private final float vortexChance;

    WeatherZone(Climate climate, Wind wind, float flashChance, float vortexChance) {
        this.climate = climate;
        this.wind = wind;
        this.flashChance = flashChance;
        this.vortexChance = vortexChance;
    }

    public static WeatherZone byIndex(int index) {
        return VALUES[index];
    }

    public Climate climate() {
        return climate;
    }

    public Wind wind() {
        return wind;
    }

    public float flashChance() {
        return flashChance;
    }

    public float vortexChance() {
        return vortexChance;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Default probabilities and durations in seconds. */
    public record Climate(double stormChance, int minClear, int maxClear, int minLight, int maxLight, int transition,
                          int minStorm, int maxStorm) {
    }

    /** Speeds in blocks per tick; turning and turbulence are relative. */
    public record Wind(float calm, float storm, float gust, float turning, float turbulence) {
    }
}
