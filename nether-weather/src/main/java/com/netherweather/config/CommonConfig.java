package com.netherweather.config;

import com.netherweather.weather.WeatherZone;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.Map;

/** Weather cycle, read by the logical server ({@code config/netherweather-common.toml}). */
public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;
    private static final Map<WeatherZone, ZoneSettings> ZONES = new EnumMap<>(WeatherZone.class);

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("ember = Nether Wastes, crimson = Crimson Forest, warped = Warped Forest,",
                "soul = Soul Sand Valley, ash = Basalt Deltas. All durations are in seconds.");
        for (WeatherZone zone : WeatherZone.values()) {
            WeatherZone.Climate climate = zone.climate();
            builder.push(zone.id());
            ZONES.put(zone, new ZoneSettings(
                    builder.comment("Whether this biome has weather at all.").define("enabled", true),
                    builder.comment("Chance that light weather grows into a storm instead of clearing up.")
                            .defineInRange("stormChance", climate.stormChance(), 0.0, 1.0),
                    seconds(builder, "minClear", climate.minClear()), seconds(builder, "maxClear", climate.maxClear()),
                    seconds(builder, "minLight", climate.minLight()), seconds(builder, "maxLight", climate.maxLight()),
                    seconds(builder, "transition", climate.transition()),
                    seconds(builder, "minStorm", climate.minStorm()), seconds(builder, "maxStorm", climate.maxStorm())));
            builder.pop();
        }
        SPEC = builder.build();
    }

    private CommonConfig() {
    }

    private static ForgeConfigSpec.IntValue seconds(ForgeConfigSpec.Builder builder, String name, int value) {
        return builder.defineInRange(name, value, 5, 14400);
    }

    public static ZoneSettings settings(WeatherZone zone) {
        return ZONES.get(zone);
    }

    public record ZoneSettings(ForgeConfigSpec.BooleanValue enabled, ForgeConfigSpec.DoubleValue stormChance,
                               ForgeConfigSpec.IntValue minClear, ForgeConfigSpec.IntValue maxClear,
                               ForgeConfigSpec.IntValue minLight, ForgeConfigSpec.IntValue maxLight,
                               ForgeConfigSpec.IntValue transition,
                               ForgeConfigSpec.IntValue minStorm, ForgeConfigSpec.IntValue maxStorm) {
    }
}
