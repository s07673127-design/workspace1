package com.netherweather.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.netherweather.client.ClientWeather;
import com.netherweather.client.ZoneLook;
import com.netherweather.client.ZoneMap;
import com.netherweather.config.ClientConfig;
import com.netherweather.weather.WeatherZone;
import net.minecraft.client.renderer.texture.DynamicTexture;

import java.util.Arrays;

/** The weather around the camera as three tiny textures, so that the shaders can look up the weather at any place. */
final class WeatherMapTextures {
    /** Extinction per block that corresponds to an alpha of 1. */
    static final float MAX_DENSITY = 0.09F;

    /** RGB fog colour, A density. */
    final DynamicTexture fog = create();
    /** R deposit, G darkness, B storminess. */
    final DynamicTexture info = create();
    /** RGB deposit colour. */
    final DynamicTexture cover = create();
    private long uploaded = Long.MIN_VALUE;

    private static DynamicTexture create() {
        DynamicTexture texture = new DynamicTexture(ZoneMap.SIZE, ZoneMap.SIZE, true);
        texture.setFilter(true, false);
        return texture;
    }

    void update(ClientWeather weather, long tick) {
        if (uploaded == tick) {
            return;
        }
        uploaded = tick;
        NativeImage fogPixels = fog.getPixels();
        NativeImage infoPixels = info.getPixels();
        NativeImage coverPixels = cover.getPixels();
        if (fogPixels == null || infoPixels == null || coverPixels == null) {
            return;
        }
        ZoneMap map = weather.map();
        float[][] zones = new float[WeatherZone.COUNT][];
        for (int zone = 0; zone < zones.length; zone++) {
            zones[zone] = properties(weather, zone);
        }
        float[] sum = new float[10];
        for (int cell = 0; cell < ZoneMap.SIZE * ZoneMap.SIZE; cell++) {
            Arrays.fill(sum, 0.0F);
            for (int zone = 0; zone < zones.length; zone++) {
                float weight = map.weight(cell, zone);
                if (weight > 0.0F) {
                    for (int i = 0; i < sum.length; i++) {
                        sum[i] += zones[zone][i] * weight;
                    }
                }
            }
            int x = cell % ZoneMap.SIZE;
            int y = cell / ZoneMap.SIZE;
            fogPixels.setPixelRGBA(x, y, pack(sum[0], sum[1], sum[2], sum[3]));
            infoPixels.setPixelRGBA(x, y, pack(sum[4], sum[5], sum[6], 1.0F));
            coverPixels.setPixelRGBA(x, y, pack(sum[7], sum[8], sum[9], 1.0F));
        }
        fog.upload();
        info.upload();
        cover.upload();
    }

    private static float[] properties(ClientWeather weather, int zone) {
        ZoneLook look = ZoneLook.of(zone);
        float intensity = weather.intensity(zone);
        float storm = ClientWeather.storminess(intensity);
        float density = look.density * (0.16F * Math.min(1.0F, intensity / 0.3F) + 0.84F * storm)
                * (1.0F + 0.35F * weather.gust(zone)) * ClientConfig.FOG_DENSITY.get().floatValue();
        return new float[]{look.fog(0, intensity), look.fog(1, intensity), look.fog(2, intensity), density / MAX_DENSITY,
                weather.cover(zone) * look.coverAmount, look.darkness * storm, storm,
                look.cover[0], look.cover[1], look.cover[2]};
    }

    private static int pack(float r, float g, float b, float a) {
        return channel(a) << 24 | channel(b) << 16 | channel(g) << 8 | channel(r);
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255.0F)));
    }
}
