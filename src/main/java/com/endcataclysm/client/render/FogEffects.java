package com.endcataclysm.client.render;

import com.endcataclysm.client.ClientEventState;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.SupernovaTimeline;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.ViewportEvent;

/** Blends fog colour and distance on top of whatever the game (or another mod) calculated. */
public final class FogEffects {
    static final float[] FOG = {0.300F, 0.135F, 0.430F};
    static final float[] RAIN = {0.130F, 0.055F, 0.215F};
    static final float[] WIND = {0.120F, 0.080F, 0.190F};
    static final float[] STORM = {0.082F, 0.026F, 0.140F};
    static final float[] NOVA_DARK = {0.010F, 0.004F, 0.020F};
    static final float[] NOVA_GLOW = {0.430F, 0.200F, 0.620F};

    /** Fog colour of the current frame, reused by the sky so that horizon and distant terrain match. */
    private static final float[] CURRENT = new float[3];

    private FogEffects() {
    }

    static float[] currentColor() {
        return CURRENT;
    }

    public static void applyColor(ViewportEvent.ComputeFogColor event) {
        CURRENT[0] = event.getRed();
        CURRENT[1] = event.getGreen();
        CURRENT[2] = event.getBlue();
        if (isOverridden(event)) {
            return;
        }
        float partialTick = (float) event.getPartialTick();
        mix(FOG, ClientEventState.intensity(EndEventType.END_FOG, partialTick));
        mix(RAIN, ClientEventState.intensity(EndEventType.END_RAIN, partialTick) * 0.75F);
        mix(WIND, ClientEventState.intensity(EndEventType.END_WIND, partialTick) * 0.6F);
        float storm = ClientEventState.intensity(EndEventType.END_STORM, partialTick);
        if (storm > 0.0F) {
            mix(STORM, storm * 0.95F);
            add(0.24F, 0.12F, 0.36F, LightningRenderer.skyFlash(partialTick) * 0.5F);
        }
        float nova = ClientEventState.intensity(EndEventType.SUPERNOVA, partialTick);
        if (nova > 0.0F) {
            float progress = ClientEventState.progress(EndEventType.SUPERNOVA, partialTick);
            float brightness = Math.min(1.0F, ClientConfig.SUPERNOVA_BRIGHTNESS.get().floatValue());
            mix(NOVA_DARK, nova * SupernovaTimeline.darkness(progress));
            mix(NOVA_GLOW, nova * SupernovaTimeline.skyGlow(progress) * brightness * 0.8F);
        }
        event.setRed(CURRENT[0]);
        event.setGreen(CURRENT[1]);
        event.setBlue(CURRENT[2]);
    }

    public static void applyDistance(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || isOverridden(event)) {
            return;
        }
        float partialTick = (float) event.getPartialTick();
        float near = event.getNearPlaneDistance();
        float far = event.getFarPlaneDistance();
        float weight = ClientEventState.intensity(EndEventType.END_FOG, partialTick);
        float newFar = approach(far, 38.0F, weight);
        float newNear = Mth.lerp(weight, near, 0.0F);
        weight = ClientEventState.intensity(EndEventType.END_STORM, partialTick);
        newFar = approach(newFar, 92.0F, weight);
        newNear = Mth.lerp(weight, newNear, 6.0F);
        weight = ClientEventState.intensity(EndEventType.END_RAIN, partialTick);
        newFar = approach(newFar, 130.0F, weight);
        newNear = Mth.lerp(weight, newNear, 12.0F);
        weight = ClientEventState.intensity(EndEventType.END_WIND, partialTick);
        newFar = approach(newFar, 160.0F, weight);

        if (newFar < far - 0.01F || newNear < near - 0.01F) {
            event.setNearPlaneDistance(Math.min(newNear, newFar * 0.8F));
            event.setFarPlaneDistance(newFar);
            event.setFogShape(FogShape.SPHERE);
            event.setCanceled(true);
        }
    }

    /** Moves on a logarithmic scale: a linear blend would seem to do nothing at first and then slam shut. */
    private static float approach(float from, float to, float weight) {
        return weight <= 0.0F || from <= to ? from : (float) (from * Math.pow(to / from, weight));
    }

    /** Lava, water, powder snow, blindness and darkness keep their own fog. */
    private static boolean isOverridden(ViewportEvent event) {
        return event.getCamera().getFluidInCamera() != FogType.NONE
                || event.getCamera().getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
    }

    private static void mix(float[] color, float weight) {
        if (weight > 0.0F) {
            for (int i = 0; i < 3; i++) {
                CURRENT[i] = Mth.lerp(weight, CURRENT[i], color[i]);
            }
        }
    }

    private static void add(float r, float g, float b, float weight) {
        CURRENT[0] = Math.min(1.0F, CURRENT[0] + r * weight);
        CURRENT[1] = Math.min(1.0F, CURRENT[1] + g * weight);
        CURRENT[2] = Math.min(1.0F, CURRENT[2] + b * weight);
    }
}
