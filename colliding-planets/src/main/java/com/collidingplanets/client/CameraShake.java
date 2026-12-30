package com.collidingplanets.client;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.client.render.Fireball;
import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.sky.FinaleTimeline;
import com.collidingplanets.sky.GrandMoments;
import com.collidingplanets.sky.Smooth;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The ground seems to tremble. Only the picture moves: the player looks and aims at the same point as before. */
@Mod.EventBusSubscriber(modid = CollidingPlanets.ID, value = Dist.CLIENT)
public final class CameraShake {
    private static float roll;

    private CameraShake() {
    }

    /** The roll of the camera in this picture, with that of other mods. */
    public static float roll() {
        return roll;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void shake(ViewportEvent.ComputeCameraAngles event) {
        SkyFrame f = SkyFrame.current();
        double wish = ClientConfig.CAMERA_SHAKE.get() * Minecraft.getInstance().options.screenEffectScale().get();
        double strength = f == null || wish <= 0.0 ? 0.0 : Math.min(3.0, strength(f, (float) event.getPartialTick())) * wish;
        if (strength > 0.003) {
            event.setPitch((float) Mth.clamp(event.getPitch() + strength * tremble(f.seconds, 11.0), -90.0, 90.0));
            event.setYaw((float) (event.getYaw() + strength * tremble(f.seconds, 47.0)));
            event.setRoll((float) (event.getRoll() + strength * 0.8 * tremble(f.seconds, 83.0)));
        }
        roll = event.getRoll();
    }

    /** The largest turn in degrees. */
    private static double strength(SkyFrame f, float partialTick) {
        double s = 0.0;
        if (f.finale >= 0.0 && f.finale < 1.0) {
            double seconds = ClientSky.finaleSeconds();
            s = 0.30 * Smooth.step(0.05, FinaleTimeline.CONTACT, f.finale) * (1.0 - Smooth.step(FinaleTimeline.BLAST, FinaleTimeline.BLAST + 0.2, f.finale))
                    + jolt(f.finale, seconds, FinaleTimeline.CONTACT, 1.1, 5.0) + jolt(f.finale, seconds, FinaleTimeline.BLAST, 2.6, 9.0);
        }
        for (CosmicEvent e : CosmicEvent.values()) {
            ActiveEvent a = f.active(e);
            if (a != null) {
                s += of(e, SkyFrame.progress(a, partialTick), a.duration() / 20.0) * f.strength(e);
            }
        }
        return s;
    }

    private static double of(CosmicEvent event, double t, double seconds) {
        return switch (event) {
            case SUPERNOVA -> 0.18 * swell(t, GrandMoments.SUPERNOVA - 0.05, 0.05) + jolt(t, seconds, GrandMoments.SUPERNOVA, 2.0, 7.0);
            case GALAXY_COLLISION -> 0.40 * swell(t, GrandMoments.GALAXIES_MEET, 0.05) + 0.60 * swell(t, GrandMoments.GALAXIES_MERGE, 0.05);
            case MOON_IMPACT -> jolt(t, seconds, GrandMoments.MOON_HIT, 1.8, 6.0);
            case STAR_COLLISION -> 0.30 * swell(t, GrandMoments.STARS_CRASH - 0.03, 0.05) + jolt(t, seconds, GrandMoments.STARS_CRASH, 2.3, 7.0);
            // The giant pulls at the ground for as long as it is near.
            case ROGUE_GIANT -> 0.45 * swell(t, 0.5, 0.17) * (0.6 + 0.4 * Math.sin(t * seconds * 0.7));
            case ASTEROID_STORM -> {
                double s = 0.05;
                for (int i = 0; i < GrandMoments.ASTEROID_HITS; i++) {
                    s += jolt(t, seconds, GrandMoments.asteroidHit(i), 0.75, 2.2);
                }
                yield s;
            }
            case METEOR_FIREBALL -> jolt(t, seconds, Fireball.BOOM, 0.5, 1.6);
            case PLANETARY_FRAGMENTATION -> 0.10 + 0.14 * Math.pow(0.5 + 0.5 * Math.sin(t * seconds * 0.45), 6.0);
            case COSMIC_SUPERSTORM -> 0.07;
            default -> 0.0;
        };
    }

    /** A blow that fades within some seconds. */
    private static double jolt(double t, double seconds, double moment, double strength, double fall) {
        double after = (t - moment) * seconds;
        return after <= 0.0 ? 0.0 : strength * Math.min(1.0, after * 6.0) * Math.exp(-after / fall);
    }

    private static double swell(double t, double middle, double width) {
        double x = (t - middle) / width;
        return Math.exp(-x * x);
    }

    /** -1 to 1: a slow sway with a quick tremble on top. */
    private static double tremble(double seconds, double lane) {
        return 0.55 * noise(seconds * 5.5 + lane) + 0.45 * noise(seconds * 14.0 + lane * 3.0);
    }

    private static double noise(double x) {
        double cell = Math.floor(x);
        double t = Smooth.step(0.0, 1.0, x - cell);
        return random(cell) * (1.0 - t) + random(cell + 1.0) * t;
    }

    private static double random(double cell) {
        return Mth.frac(Math.sin(cell * 12.9898) * 43758.5453) * 2.0 - 1.0;
    }
}
