package com.collidingplanets.client;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.client.render.Fireball;
import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.sky.Countdown;
import com.collidingplanets.sky.FinaleTimeline;
import com.collidingplanets.sky.GrandMoments;
import com.collidingplanets.sky.PlanetPath;
import com.collidingplanets.sky.Smooth;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** All numbers of one picture, worked out once at its beginning. Null while there is nothing to show. */
@Mod.EventBusSubscriber(modid = CollidingPlanets.ID, value = Dist.CLIENT)
public final class SkyFrame {
    private static SkyFrame current;

    public final double day;
    public final double seconds;
    public final double finale;
    public final PlanetPath.Pair planets;
    /** Towards the sun. The moon is on the other side. */
    public final Vector3f sun;
    /** 1 at noon, 0 at night. */
    public final float daylight;
    /** 1 with a clear sky, close to 0 in the rain. */
    public final float clear;
    public final boolean horizon;
    /** Part of the sun hidden by an eclipse. */
    public final float sunCovered;
    /** Bright light of a fireball or of the collision. */
    public final float flash;
    /** How much the planets rule the sky: 0 until day 40, 1 on day 95. */
    public final float presence;
    public final float remnant;
    /** Light of an exploded star. */
    public final float afterglow;
    private final float[] strength = new float[CosmicEvent.values().length];
    private final ActiveEvent[] active = new ActiveEvent[CosmicEvent.values().length];

    private SkyFrame(ClientLevel level, float partialTick) {
        day = Countdown.exactDay(ClientSky.elapsed(partialTick));
        seconds = ClientSky.seconds(partialTick);
        finale = ClientSky.finale(partialTick);
        planets = finale >= 0.0 ? PlanetPath.during(finale) : PlanetPath.at(day);
        float angle = level.getTimeOfDay(partialTick) * Mth.TWO_PI;
        horizon = level.effects().skyType() == DimensionSpecialEffects.SkyType.NORMAL;
        sun = horizon ? new Vector3f(-Mth.sin(angle), Mth.cos(angle), 0.0F) : new Vector3f(-0.35F, -0.45F, 0.82F).normalize();
        daylight = horizon ? Mth.clamp(Mth.cos(angle) * 2.0F + 0.5F, 0.0F, 1.0F) : 0.0F;
        clear = horizon ? 1.0F - 0.93F * level.getRainLevel(partialTick) : 1.0F;
        for (CosmicEvent e : CosmicEvent.values()) {
            ActiveEvent a = ClientSky.find(e);
            active[e.ordinal()] = a;
            strength[e.ordinal()] = a == null ? 0.0F : a.strength(partialTick);
        }
        ActiveEvent eclipse = active(CosmicEvent.SOLAR_ECLIPSE);
        sunCovered = eclipse == null ? 0.0F : (float) covered(progress(eclipse, partialTick)) * strength(CosmicEvent.SOLAR_ECLIPSE);
        boolean flashes = ClientConfig.FLASHES.get() && !Minecraft.getInstance().options.hideLightningFlash().get();
        ActiveEvent fireball = active(CosmicEvent.METEOR_FIREBALL);
        float ball = fireball == null ? 0.0F : Fireball.flash(progress(fireball, partialTick)) * 0.45F;
        float blast = finale < 0.0 ? 0.0F : (float) FinaleTimeline.flash(finale);
        ActiveEvent nova = active(CosmicEvent.SUPERNOVA);
        ActiveEvent hit = active(CosmicEvent.MOON_IMPACT);
        ActiveEvent suns = active(CosmicEvent.STAR_COLLISION);
        ActiveEvent rocks = active(CosmicEvent.ASTEROID_STORM);
        double burst = Math.max(nova == null ? 0.0 : 0.95 * GrandMoments.flash(GrandMoments.SUPERNOVA, 0.045, progress(nova, partialTick)),
                hit == null ? 0.0 : 0.60 * GrandMoments.flash(GrandMoments.MOON_HIT, 0.030, progress(hit, partialTick)));
        double glow = 0.0;
        if (nova != null) {
            glow = GrandMoments.afterglow(GrandMoments.SUPERNOVA, progress(nova, partialTick)) * strength(CosmicEvent.SUPERNOVA);
        }
        if (suns != null) {
            double t = progress(suns, partialTick);
            burst = Math.max(burst, 0.95 * GrandMoments.flash(GrandMoments.STARS_CRASH, 0.045, t));
            glow = Math.max(glow, 0.8 * GrandMoments.afterglow(GrandMoments.STARS_CRASH, t) * strength(CosmicEvent.STAR_COLLISION));
        }
        if (rocks != null) {
            for (int i = 0; i < GrandMoments.ASTEROID_HITS; i++) {
                burst = Math.max(burst, 0.16 * GrandMoments.flash(GrandMoments.asteroidHit(i), 0.016, progress(rocks, partialTick)));
            }
        }
        afterglow = (float) glow * clear;
        flash = Math.max(Math.max(ball, (float) burst) * clear, blast) * (flashes ? 1.0F : 0.25F);
        double growing = Smooth.step(40.0, 95.0, day);
        presence = (float) (finale < 0.0 ? growing : Math.max(growing * (1.0 - FinaleTimeline.dissolve(finale)), 0.0));
        remnant = finale < 0.0 ? 0.0F : (float) FinaleTimeline.remnant(finale);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void begin(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            ClientLevel level = Minecraft.getInstance().level;
            current = ClientSky.isShownIn(level) ? new SkyFrame(level, event.renderTickTime) : null;
        }
    }

    public static SkyFrame current() {
        return current;
    }

    /** 0 to 1 over the whole length of an event. */
    public static double progress(ActiveEvent event, float partialTick) {
        return Smooth.clamp((event.age() + partialTick) / event.duration());
    }

    /** The disc crosses the sun in a line. In the middle, the sun is hidden except for its corona. */
    public static double offset(double progress) {
        return (0.5 - progress) * 2.0 * 2.9;
    }

    private static double covered(double progress) {
        return 1.0 - Smooth.clamp(Math.abs(offset(progress)) / 2.4);
    }

    public ActiveEvent active(CosmicEvent event) {
        return active[event.ordinal()];
    }

    /** 0 to 1. The superstorm joins in where it contains the effect of another event. */
    public float strength(CosmicEvent event) {
        return strength[event.ordinal()];
    }

    public float withStorm(CosmicEvent event, float share) {
        return Math.max(strength(event), strength(CosmicEvent.COSMIC_SUPERSTORM) * share);
    }

    public float night() {
        return 1.0F - daylight;
    }
}
