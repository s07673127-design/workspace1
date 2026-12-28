package com.netherweather.client;

import com.netherweather.weather.WeatherZone;

/** Colours and optical properties of each zone's weather. Colours are linear 0..1 RGB. */
public enum ZoneLook {
    EMBER(rgb(0.30F, 0.085F, 0.025F), rgb(0.50F, 0.165F, 0.040F), rgb(1.00F, 0.42F, 0.10F),
            rgb(0.150F, 0.085F, 0.065F), 0.45F, 0.12F, 0.034F, 46.0F),
    CRIMSON(rgb(0.30F, 0.022F, 0.028F), rgb(0.42F, 0.028F, 0.040F), rgb(1.00F, 0.13F, 0.14F),
            rgb(0.460F, 0.030F, 0.045F), 0.80F, 0.14F, 0.044F, 38.0F),
    WARPED(rgb(0.035F, 0.150F, 0.175F), rgb(0.045F, 0.310F, 0.330F), rgb(0.20F, 1.00F, 0.90F),
            rgb(0.060F, 0.420F, 0.410F), 0.70F, 0.14F, 0.040F, 42.0F),
    SOUL(rgb(0.120F, 0.215F, 0.245F), rgb(0.300F, 0.430F, 0.480F), rgb(0.45F, 0.88F, 1.00F),
            rgb(0.560F, 0.690F, 0.730F), 0.75F, 0.10F, 0.062F, 27.0F),
    ASH(rgb(0.150F, 0.130F, 0.130F), rgb(0.175F, 0.155F, 0.155F), rgb(1.00F, 0.36F, 0.08F),
            rgb(0.165F, 0.155F, 0.155F), 0.85F, 0.26F, 0.056F, 33.0F);

    private static final ZoneLook[] VALUES = values();

    /** Fog in light weather, fog in a storm, glow of flashes, and the deposit left on surfaces. */
    public final float[] lightFog;
    public final float[] stormFog;
    public final float[] flash;
    public final float[] cover;
    public final float coverAmount;
    public final float darkness;
    /** Extinction per block inside the densest part of a storm cloud. */
    public final float density;
    /** Distance at which vanilla terrain fog closes in a full storm. */
    public final float stormVisibility;

    ZoneLook(float[] lightFog, float[] stormFog, float[] flash, float[] cover, float coverAmount, float darkness,
             float density, float stormVisibility) {
        this.lightFog = lightFog;
        this.stormFog = stormFog;
        this.flash = flash;
        this.cover = cover;
        this.coverAmount = coverAmount;
        this.darkness = darkness;
        this.density = density;
        this.stormVisibility = stormVisibility;
    }

    public static ZoneLook of(int zone) {
        return VALUES[zone];
    }

    public static ZoneLook of(WeatherZone zone) {
        return VALUES[zone.ordinal()];
    }

    /** Fog colour at the given intensity. */
    public float fog(int channel, float intensity) {
        return lightFog[channel] + (stormFog[channel] - lightFog[channel]) * ClientWeather.storminess(intensity);
    }

    private static float[] rgb(float r, float g, float b) {
        return new float[]{r, g, b};
    }
}
