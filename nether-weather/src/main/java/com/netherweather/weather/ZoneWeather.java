package com.netherweather.weather;

/**
 * Weather of one biome group. The intensity is a pure function of game time, so this only has to be sent when the stage
 * changes, and it is continuous across every change because each stage starts from the intensity it replaced.
 */
public record ZoneWeather(WeatherStage stage, long start, int duration, float from) {
    private static final float SETTLE_TICKS = 500.0F;

    public static ZoneWeather calm(long now, int duration) {
        return new ZoneWeather(WeatherStage.CLEAR, now, duration, 0.0F);
    }

    public ZoneWeather then(WeatherStage next, long now, int nextDuration) {
        return new ZoneWeather(next, now, Math.max(1, nextDuration), intensity(now));
    }

    public boolean isOver(long now) {
        // A start in the future means that the world clock was turned back.
        return now >= start + duration || now < start;
    }

    /** 0 = clear, {@link WeatherStage#LIGHT_LEVEL} = light weather, 1 = full storm. */
    public float intensity(double time) {
        double ramp = stage.isTransition() ? duration : Math.min(SETTLE_TICKS, duration * 0.5);
        float t = (float) Math.max(0.0, Math.min(1.0, (time - start) / ramp));
        return from + (stage.target() - from) * t * t * (3.0F - 2.0F * t);
    }
}
