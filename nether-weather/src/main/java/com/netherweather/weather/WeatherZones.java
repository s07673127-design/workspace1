package com.netherweather.weather;

import com.netherweather.NetherWeather;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** Maps biomes to weather through the biome tags {@code netherweather:weather_<zone>}, open to other mods and packs. */
public final class WeatherZones {
    @SuppressWarnings("unchecked")
    private static final TagKey<Biome>[] TAGS = new TagKey[WeatherZone.COUNT];

    static {
        for (WeatherZone zone : WeatherZone.values()) {
            TAGS[zone.ordinal()] = TagKey.create(Registries.BIOME, NetherWeather.id("weather_" + zone.id()));
        }
    }

    private WeatherZones() {
    }

    public static boolean isNether(Level level) {
        return level.dimension() == Level.NETHER;
    }

    /** @return the zone, or {@code null} for the placeholder biome that clients report for chunks they do not have. */
    public static WeatherZone of(Holder<Biome> biome) {
        for (WeatherZone zone : WeatherZone.values()) {
            if (biome.is(TAGS[zone.ordinal()])) {
                return zone;
            }
        }
        return biome.is(Biomes.PLAINS) ? null : WeatherZone.EMBER;
    }
}
