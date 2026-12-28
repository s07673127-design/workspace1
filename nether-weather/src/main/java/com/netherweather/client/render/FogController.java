package com.netherweather.client.render;

import com.mojang.blaze3d.shaders.FogShape;
import com.netherweather.client.ClientWeather;
import com.netherweather.client.ZoneLook;
import com.netherweather.config.ClientConfig;
import com.netherweather.config.GraphicsPreset;
import com.netherweather.weather.WeatherZone;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;

/** Blends colour and distance of the regular terrain fog, which forms the haze behind the volumetric weather. */
public final class FogController {
    private FogController() {
    }

    public static void color(ViewportEvent.ComputeFogColor event) {
        if (isOverridden(event)) {
            return;
        }
        ClientWeather weather = ClientWeather.get();
        float partialTick = (float) event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        float flash = weather.flashAtCamera(camera, partialTick) * 0.5F;
        float r = event.getRed();
        float g = event.getGreen();
        float b = event.getBlue();
        float red = r;
        float green = g;
        float blue = b;
        for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
            float share = weather.share(zone, partialTick);
            if (share > 0.0F) {
                ZoneLook look = ZoneLook.of(zone);
                float intensity = weather.intensity(zone);
                float weight = share * (0.35F * Math.min(1.0F, intensity / 0.3F) + 0.65F * ClientWeather.storminess(intensity));
                float dim = 1.0F - 0.35F * look.darkness * ClientWeather.storminess(intensity);
                red += weight * (look.fog(0, intensity) * dim - r) + share * flash * look.flash[0] * 0.5F;
                green += weight * (look.fog(1, intensity) * dim - g) + share * flash * look.flash[1] * 0.5F;
                blue += weight * (look.fog(2, intensity) * dim - b) + share * flash * look.flash[2] * 0.5F;
            }
        }
        event.setRed(Mth.clamp(red, 0.0F, 1.0F));
        event.setGreen(Mth.clamp(green, 0.0F, 1.0F));
        event.setBlue(Mth.clamp(blue, 0.0F, 1.0F));
    }

    public static void distance(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || isOverridden(event)) {
            return;
        }
        ClientWeather weather = ClientWeather.get();
        float partialTick = (float) event.getPartialTick();
        // Volumetric fog already hides the distance, so the plain fog can stay farther away there.
        float relief = ClientConfig.PRESET.get() != GraphicsPreset.LOW && ClientConfig.VOLUMETRIC_FOG.get() ? 1.7F : 1.0F;
        float far = event.getFarPlaneDistance();
        double logarithm = Math.log(far);
        double shift = 0.0;
        for (int zone = 0; zone < WeatherZone.COUNT; zone++) {
            float storm = ClientWeather.storminess(weather.intensity(zone));
            float visibility = ZoneLook.of(zone).stormVisibility * relief * (1.0F - 0.25F * weather.gust(zone));
            if (visibility < far) {
                shift += weather.share(zone, partialTick) * storm * (Math.log(visibility) - logarithm);
            }
        }
        shift *= Math.min(1.0, ClientConfig.FOG_DENSITY.get()) * (1.0F - 0.5F * weather.shelter(partialTick));
        if (shift < -0.001) {
            float newFar = (float) Math.exp(logarithm + shift);
            event.setFarPlaneDistance(newFar);
            event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), newFar * 0.1F));
            event.setFogShape(FogShape.SPHERE);
            event.setCanceled(true);
        }
    }

    /** Lava, water, powder snow, blindness and darkness keep their own fog. */
    private static boolean isOverridden(ViewportEvent event) {
        return event.getCamera().getFluidInCamera() != FogType.NONE
                || event.getCamera().getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
    }
}
