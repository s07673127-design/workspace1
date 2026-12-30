package com.collidingplanets.client;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.sky.FinaleTimeline;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** The colours of sky, horizon, clouds and landscape. Everything here is paint: real light levels never change. */
@Mod.EventBusSubscriber(modid = CollidingPlanets.ID, value = Dist.CLIENT)
public final class SkyMood {
    private SkyMood() {
    }

    public static Vec3 sky(Vec3 color) {
        SkyFrame f = SkyFrame.current();
        return f == null ? color : paint(f, color, 1.0F);
    }

    public static Vec3 clouds(Vec3 color) {
        SkyFrame f = SkyFrame.current();
        return f == null ? color : paint(f, color, 0.8F);
    }

    public static float stars(float brightness) {
        SkyFrame f = SkyFrame.current();
        return f == null ? brightness : Math.max(brightness * (1.0F - 0.7F * f.flash), smooth(0.75F, 1.0F, f.sunCovered) * 0.45F);
    }

    /** The darkness in which Starlit shows its stars, 0 to 1. */
    public static float deepSky(float darkness) {
        SkyFrame f = SkyFrame.current();
        if (f == null || !f.horizon) {
            return darkness;
        }
        return Math.max(darkness * (1.0F - 0.95F * f.flash) * (1.0F - 0.45F * f.afterglow), smooth(0.75F, 1.0F, f.sunCovered) * 0.75F * f.clear);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        SkyFrame f = SkyFrame.current();
        if (f == null || !f.horizon || event.getCamera().getFluidInCamera() != FogType.NONE
                || event.getCamera().getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) {
            return;
        }
        Vec3 c = paint(f, new Vec3(event.getRed(), event.getGreen(), event.getBlue()), 0.85F);
        event.setRed((float) c.x);
        event.setGreen((float) c.y);
        event.setBlue((float) c.z);
    }

    private static Vec3 paint(SkyFrame f, Vec3 in, float amount) {
        if (!f.horizon) {
            return in;
        }
        Vector3f c = new Vector3f((float) in.x, (float) in.y, (float) in.z);
        float day = f.daylight;
        float clear = f.clear;
        // Two huge worlds: violet daylight, and nights that never get quite dark.
        mix(c, 0.46F, 0.34F, 0.58F, 0.42F * f.presence * day * amount);
        c.add(0.075F * f.presence * f.night() * clear, 0.052F * f.presence * f.night() * clear, 0.115F * f.presence * f.night() * clear);
        c.add(0.055F * f.remnant * f.night() * clear, 0.025F * f.remnant * f.night() * clear, 0.070F * f.remnant * f.night() * clear);
        c.add(0.16F * f.afterglow * amount, 0.24F * f.afterglow * amount, 0.36F * f.afterglow * amount);
        float wind = f.withStorm(CosmicEvent.SOLAR_WIND, 0.7F) * clear;
        if (wind > 0.0F) {
            float t = (float) f.seconds * 0.11F;
            mix(c, 0.10F + 0.10F * Mth.sin(t) + 0.35F * day, 0.20F + 0.12F * Mth.sin(t + 2.1F) + 0.30F * day,
                    0.28F + 0.10F * Mth.sin(t + 4.2F) + 0.40F * day, 0.34F * wind * amount);
        }
        float glare = f.strength(CosmicEvent.PLANETARY_GLARE);
        mix(c, 0.30F + 0.45F * day, 0.20F + 0.35F * day, 0.34F + 0.30F * day, 0.32F * glare * amount);
        float blood = f.strength(CosmicEvent.BLOOD_SKY);
        mix(c, 0.30F + 0.36F * day, 0.012F + 0.04F * day, 0.015F + 0.03F * day, 0.88F * blood * amount);
        float storm = f.strength(CosmicEvent.COSMIC_SUPERSTORM);
        mix(c, 0.16F, 0.05F, 0.26F, 0.45F * storm * amount);
        float shade = smooth(0.25F, 1.0F, f.sunCovered);
        c.mul(1.0F - 0.90F * shade, 1.0F - 0.88F * shade, 1.0F - 0.80F * shade);
        c.mul(1.0F - 0.45F * f.strength(CosmicEvent.LUNAR_ECLIPSE) * f.night());
        if (f.finale >= 0.0) {
            float turmoil = (float) FinaleTimeline.turmoil(f.finale);
            float t = (float) f.seconds * 0.23F;
            mix(c, 0.34F + 0.16F * Mth.sin(t), 0.14F + 0.05F * Mth.sin(t * 1.3F + 1.0F), 0.30F + 0.16F * Mth.sin(t + 2.6F), 0.62F * turmoil * amount);
        }
        mix(c, 1.0F, 0.96F, 0.90F, 0.92F * f.flash);
        return new Vec3(Mth.clamp(c.x, 0.0F, 1.0F), Mth.clamp(c.y, 0.0F, 1.0F), Mth.clamp(c.z, 0.0F, 1.0F));
    }

    /** One pixel of the light texture. skyLevel is 0 to 15. */
    public static void landscape(Vector3f c, int skyLevel) {
        SkyFrame f = SkyFrame.current();
        if (f == null || skyLevel == 0 || !f.horizon || !ClientConfig.LANDSCAPE_LIGHT.get()) {
            return;
        }
        float open = skyLevel / 15.0F;
        open *= open;
        float night = f.night() * f.clear;
        float blue = 0.14F * f.presence + 0.10F * f.strength(CosmicEvent.PLANETARY_GLARE) + 0.10F * f.withStorm(CosmicEvent.AURORA_STORM, 0.8F)
                + 0.05F * f.strength(CosmicEvent.CLOSE_MOON);
        float red = 0.13F * f.presence + 0.12F * f.strength(CosmicEvent.PLANETARY_GLARE) + 0.14F * f.strength(CosmicEvent.GIANT_SOLAR_FLARE)
                + 0.05F * f.strength(CosmicEvent.CLOSE_MOON) + 0.09F * f.remnant;
        if (f.finale >= 0.0) {
            red += 0.40F * (float) FinaleTimeline.glow(f.finale);
            blue += 0.16F * (float) FinaleTimeline.glow(f.finale) + 0.05F * f.remnant;
        }
        c.add(open * night * (red + blue * 0.35F), open * night * (blue * 0.65F + red * 0.45F), open * night * (blue + red * 0.30F));
        c.add(open * 0.28F * f.afterglow, open * 0.36F * f.afterglow, open * 0.46F * f.afterglow);
        float shade = open * smooth(0.25F, 1.0F, f.sunCovered);
        c.mul(1.0F - 0.70F * shade, 1.0F - 0.68F * shade, 1.0F - 0.55F * shade);
        float blood = open * f.strength(CosmicEvent.BLOOD_SKY);
        c.mul(1.0F + 0.10F * blood, 1.0F - 0.42F * blood, 1.0F - 0.46F * blood);
        c.add(0.10F * blood * f.night(), 0.0F, 0.0F);
        float flash = open * f.flash;
        c.add(flash * 0.9F, flash * 0.86F, flash * 0.80F);
        c.set(Mth.clamp(c.x, 0.0F, 1.0F), Mth.clamp(c.y, 0.0F, 1.0F), Mth.clamp(c.z, 0.0F, 1.0F));
    }

    private static void mix(Vector3f c, float r, float g, float b, float amount) {
        c.lerp(new Vector3f(r, g, b), Mth.clamp(amount, 0.0F, 1.0F));
    }

    static float smooth(float a, float b, float x) {
        float t = Mth.clamp((x - a) / (b - a), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
