package com.netherweather.weather;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WeatherSimulationTest {
    @Test
    void intensityNeverJumpsWhateverTheCycleDoes() {
        Random random = new Random(4);
        ZoneWeather weather = ZoneWeather.calm(0, 400);
        Set<WeatherStage> seen = EnumSet.noneOf(WeatherStage.class);
        float last = 0F;
        for (long now = 0; now < 400_000; now++) {
            if (weather.isOver(now) || random.nextInt(9000) == 0) {
                WeatherStage next = random.nextInt(6) == 0 ? WeatherStage.values()[random.nextInt(5)]
                        : weather.stage().next(0.5, random.nextDouble());
                weather = weather.then(next, now, 400 + random.nextInt(2000));
            }
            float value = weather.intensity(now);
            assertTrue(value >= 0F && value <= 1F);
            assertEquals(last, value, 0.009F, "jump at " + now + " in " + weather);
            last = value;
            seen.add(weather.stage());
        }
        assertEquals(5, seen.size());
    }

    @Test
    void stormsAreReachedOnlyThroughLightWeatherAndBuildUp() {
        for (WeatherStage stage : WeatherStage.values()) {
            for (double roll = 0; roll < 1; roll += 0.05) {
                WeatherStage next = stage.next(0.5, roll);
                assertTrue(next != WeatherStage.STORM || stage == WeatherStage.BUILDING);
                assertTrue(next != WeatherStage.BUILDING || stage == WeatherStage.LIGHT);
            }
        }
        assertEquals(WeatherStage.CLEAR, WeatherStage.LIGHT.next(0.0, 0.0));
    }

    @Test
    void windIsSmoothDeterministicAndStrongerInStorms() {
        for (WeatherZone zone : WeatherZone.values()) {
            double calm = 0;
            double storm = 0;
            float maxGust = 0;
            for (int t = 0; t < 60_000; t++) {
                float speed = WindModel.speed(zone, 99L, t, 1F);
                assertEquals(speed, WindModel.speed(zone, 99L, t, 1F));
                assertEquals(speed, WindModel.speed(zone, 99L, t + 1, 1F), 0.09F, zone + " at " + t);
                assertEquals(WindModel.angle(zone, 99L, t), WindModel.angle(zone, 99L, t + 1), 0.06F, zone + " at " + t);
                storm += speed;
                calm += WindModel.speed(zone, 99L, t, 0.1F);
                maxGust = Math.max(maxGust, WindModel.gust(zone, 99L, t, 1F));
            }
            assertTrue(storm > 4 * calm, zone + ": " + storm + " vs " + calm);
            assertTrue(maxGust > 0.8F && maxGust <= 1F);
        }
    }

    @Test
    void hashIsUniform() {
        double sum = 0;
        for (int i = 0; i < 100_000; i++) {
            float value = WindModel.hash(5L, i);
            assertTrue(value >= 0F && value < 1F);
            sum += value;
        }
        assertEquals(0.5, sum / 100_000, 0.01);
    }
}
