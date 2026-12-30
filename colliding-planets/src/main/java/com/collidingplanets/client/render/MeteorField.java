package com.collidingplanets.client.render;

import com.collidingplanets.client.SkyFrame;
import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.sky.FinaleTimeline;
import com.collidingplanets.sky.GrandMoments;
import com.collidingplanets.sky.PlanetPath;
import com.collidingplanets.sky.Smooth;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.SplittableRandom;

/**
 * Everything that flies: meteors, comets, fireballs and fragments. Nothing is stored. Each object follows from the
 * seed and the age of its event, which are the same for every player.
 */
final class MeteorField {
    private static final float[][] COLORS = {
            {0.75F, 0.88F, 1.0F}, {1.0F, 0.86F, 0.62F}, {0.55F, 1.0F, 0.78F}, {1.0F, 0.62F, 0.45F}, {0.80F, 0.68F, 1.0F}, {1.0F, 1.0F, 1.0F}};

    private MeteorField() {
    }

    /** What is farther away than the planets. */
    static void drawBehindPlanets(BufferBuilder buffer, SkyFrame f, float partialTick) {
        float seen = f.clear * (1.0F - 0.55F * f.daylight);
        ActiveEvent comets = f.active(CosmicEvent.PASSING_COMETS);
        if (comets != null) {
            for (int i = 0; i < 5; i++) {
                comet(buffer, comets, i, SkyFrame.progress(comets, partialTick), seen * f.strength(CosmicEvent.PASSING_COMETS));
            }
        }
        ActiveEvent massive = f.active(CosmicEvent.MASSIVE_COMET);
        if (massive != null) {
            massiveComet(buffer, massive, SkyFrame.progress(massive, partialTick), seen * f.strength(CosmicEvent.MASSIVE_COMET));
        }
    }

    /** A giant asteroid falls onto the moon, and its pieces form a ring that slowly fades. */
    private static void moonImpact(BufferBuilder buffer, SkyFrame f, ActiveEvent a, double t) {
        Sprites.Frame frame = OrbRenderer.moonFrame(f);
        double moon = OrbRenderer.moonRadius(f);
        float alpha = f.strength(CosmicEvent.MOON_IMPACT) * f.clear * (1.0F - 0.5F * f.daylight);
        double hitX = -0.34 * moon;
        double hitY = 0.26 * moon;
        double fall = Smooth.clamp((t - 0.08) / (GrandMoments.MOON_HIT - 0.08));
        if (t > 0.08 && t < GrandMoments.MOON_HIT) {
            double left = 1.0 - Math.pow(fall, 1.4);
            Vector3f at = frame.at(hitX - 1.15 * left, hitY + 0.62 * left);
            Vector3f behind = frame.at(hitX - 1.15 * left - 0.10 - 0.42 * fall, hitY + 0.62 * left + 0.05 + 0.23 * fall);
            float show = alpha * (float) Smooth.step(0.0, 0.15, fall);
            double size = moon * (0.24 + 0.10 * fall);
            Sprites.streak(buffer, Sprites.COMET, behind, at, 0.055 + 0.05 * fall, 14, 1.0F, 0.62F, 0.34F, show);
            Sprites.spot(buffer, Sprites.GLOW, at, size * 2.6, 1.0F, 0.50F, 0.20F, show * 0.8F);
            Sprites.spot(buffer, Sprites.ROCK, at, size, 0.37F, (float) (0.35 + 0.65 * fall), 0.72F, show);
        }
        double k = (t - GrandMoments.MOON_HIT) / (1.0 - GrandMoments.MOON_HIT);
        if (k <= 0.0) {
            return;
        }
        SplittableRandom r = new SplittableRandom(a.seed());
        float heal = alpha * (float) (1.0 - Smooth.step(0.70, 0.93, k));
        double gathered = Smooth.step(0.06, 0.42, k);
        double burst = 1.0 - Math.exp(-k * 9.0);
        for (int i = 0; i < 170; i++) {
            // First every piece flies away from the crater, then it bends into its orbit.
            double turn = 2.51 + (r.nextDouble() - 0.5) * 2.6;
            double speed = 0.5 + 3.4 * r.nextDouble();
            double x = -0.34 + Math.cos(turn) * speed * burst;
            double y = 0.26 + Math.sin(turn) * speed * burst;
            double orbit = 1.5 + 1.25 * r.nextDouble();
            double angle = r.nextDouble(Math.PI * 2.0) + f.seconds * 0.16 / Math.pow(orbit, 1.5);
            double ex = Math.cos(angle) * orbit;
            double ey = Math.sin(angle) * orbit * 0.24 + (r.nextDouble() - 0.5) * 0.06;
            double ox = ex * Math.cos(0.32) - ey * Math.sin(0.32);
            double oy = ex * Math.sin(0.32) + ey * Math.cos(0.32);
            x += (ox - x) * gathered;
            y += (oy - y) * gathered;
            double size = moon * (0.012 + 0.10 * Math.pow(r.nextDouble(), 5.0)) + 0.0012;
            float heat = (float) Smooth.clamp(1.1 - k * r.nextDouble(1.2, 3.2));
            float shape = r.nextFloat();
            float spin = r.nextFloat();
            if (gathered > 0.5 && Math.sin(angle) > 0.0 && x * x + y * y < 1.0) {
                continue;
            }
            Sprites.spot(buffer, Sprites.ROCK, frame.at(x * moon, y * moon), size, shape, Math.max(heat, 0.06F), spin, heal);
        }
    }

    /** Hundreds of rocks drift along the river; giants among them collide and burst. */
    private static void asteroidStorm(BufferBuilder buffer, SkyFrame f, ActiveEvent a, double t, double many) {
        Sprites.Frame middle = SkyRenderer.grandFrame(a);
        Vector3f flow = new Vector3f(middle.right()).mul(0.94F).add(new Vector3f(middle.up()).mul(0.34F)).normalize();
        Sprites.Frame frame = new Sprites.Frame(middle.forward(), flow, new Vector3f(flow).cross(middle.forward()).normalize());
        float alpha = f.strength(CosmicEvent.ASTEROID_STORM) * f.clear * (1.0F - 0.5F * f.daylight);
        double seconds = t * a.duration() / 20.0;
        SplittableRandom r = new SplittableRandom(a.seed());
        int count = (int) (170 * many);
        for (int i = 0; i < count; i++) {
            // The nearer a rock is, the larger and faster it looks.
            double near = Math.pow((i + 0.5) / count, 5.0);
            double size = 0.006 + 0.105 * near + 0.006 * r.nextDouble();
            double speed = 0.016 + 0.055 * near + 0.010 * r.nextDouble();
            double x = Mth.positiveModulo(r.nextDouble(3.6) + seconds * speed, 3.6) - 1.8;
            double y = (r.nextDouble() + r.nextDouble() + r.nextDouble() - 1.5) * 0.34;
            float shape = r.nextFloat();
            float spin = 0.5F + (r.nextFloat() - 0.5F) * (float) (1.0 - 0.7 * near);
            float edge = (float) Smooth.step(1.8, 1.5, Math.abs(x));
            // They come one after the other and leave the same way.
            double order = r.nextDouble();
            float there = (float) (Smooth.step(order * 0.15, order * 0.15 + 0.05, t) * (1.0 - Smooth.step(0.84 + order * 0.1, 0.89 + order * 0.1, t)));
            if (edge * there > 0.01F) {
                Sprites.spot(buffer, Sprites.ROCK, across(frame, x, y), size, shape, 0.07F, spin, alpha * edge * there);
            }
        }
        for (int i = 0; i < GrandMoments.ASTEROID_HITS; i++) {
            SplittableRandom s = new SplittableRandom(a.seed() + 91L * i);
            double x = s.nextDouble(-0.75, 0.75);
            double y = s.nextDouble(-0.20, 0.20);
            double turn = s.nextDouble(-0.5, 0.5);
            double after = (t - GrandMoments.asteroidHit(i)) * a.duration() / 20.0;
            float shape = s.nextFloat();
            if (after > -13.0 && after < 0.0) {
                float show = alpha * (float) Smooth.step(-13.0, -10.0, after);
                float heat = (float) Smooth.step(-3.0, 0.0, after) * 0.5F + 0.07F;
                double way = 0.062 * after;
                Sprites.spot(buffer, Sprites.ROCK, across(frame, x + Math.cos(turn) * (way - 0.075), y + Math.sin(turn) * (way - 0.075)), 0.105, shape, heat, 0.60F, show);
                Sprites.spot(buffer, Sprites.ROCK, across(frame, x - Math.cos(turn) * (way * 0.8 - 0.060), y - Math.sin(turn) * (way * 0.8 - 0.060)), 0.085, 1.0F - shape, heat, 0.34F, show);
            } else if (after >= 0.0 && after < 16.0) {
                double burst = 1.0 - Math.exp(-after * 0.35);
                float left = (float) (1.0 - Smooth.step(9.0, 16.0, after));
                float hot = (float) Math.exp(-after * 0.55);
                Vector3f centre = across(frame, x, y);
                Sprites.spot(buffer, Sprites.GLOW, centre, 0.16 + 0.30 * burst, 1.0F, 0.66F, 0.34F, alpha * hot);
                for (int j = 0; j < 46; j++) {
                    double angle = s.nextDouble(Math.PI * 2.0);
                    double speed = 0.06 + 0.46 * Math.pow(s.nextDouble(), 1.4);
                    double px = x + Math.cos(angle) * speed * burst + after * 0.012;
                    double py = y + Math.sin(angle) * speed * burst;
                    double size = 0.005 + 0.045 * Math.pow(s.nextDouble(), 3.0);
                    float heat = (float) Smooth.clamp(1.2 - after * s.nextDouble(0.08, 0.30));
                    if (j % 3 == 0 && hot > 0.03F) {
                        Sprites.streak(buffer, Sprites.METEOR, across(frame, x + Math.cos(angle) * speed * burst * 0.6, y + Math.sin(angle) * speed * burst * 0.6),
                                across(frame, px, py), 0.010, 3, 1.0F, 0.62F, 0.28F, alpha * hot);
                    }
                    Sprites.spot(buffer, Sprites.ROCK, across(frame, px, py), size, s.nextFloat(), Math.max(0.07F, heat), s.nextFloat(), alpha * left);
                }
            }
        }
    }

    /** x runs along the river around the whole sky, y is the height above it. */
    private static Vector3f across(Sprites.Frame frame, double x, double y) {
        double c = Math.cos(y);
        return new Vector3f(frame.forward()).mul((float) (Math.cos(x) * c)).add(new Vector3f(frame.right()).mul((float) (Math.sin(x) * c)))
                .add(new Vector3f(frame.up()).mul((float) Math.sin(y)));
    }

    static void drawInFront(BufferBuilder buffer, SkyFrame f, float partialTick) {
        double many = switch (ClientConfig.QUALITY.get()) {
            case LOW -> 0.6;
            case MEDIUM -> 1.0;
            case HIGH -> 1.5;
        };
        float seen = f.clear * (1.0F - 0.75F * f.daylight);
        shower(buffer, f, CosmicEvent.SHOOTING_STARS, partialTick, (int) (16 * many), seen, -1, 1.0);
        shower(buffer, f, CosmicEvent.METEOR_SHOWER, partialTick, (int) (150 * many), seen, 1, 1.0);
        shower(buffer, f, CosmicEvent.DOUBLE_METEOR_SHOWER, partialTick, (int) (150 * many), seen, 2, 1.1);
        shower(buffer, f, CosmicEvent.COSMIC_SUPERSTORM, partialTick, (int) (100 * many), seen, 2, 1.2);
        ActiveEvent ball = f.active(CosmicEvent.METEOR_FIREBALL);
        if (ball != null) {
            fireball(buffer, ball, SkyFrame.progress(ball, partialTick), f.clear);
        }
        ActiveEvent pieces = f.active(CosmicEvent.PLANETARY_FRAGMENTATION);
        if (pieces != null && f.finale < 0.0) {
            fragments(buffer, f, pieces, SkyFrame.progress(pieces, partialTick));
        }
        ActiveEvent impact = f.active(CosmicEvent.MOON_IMPACT);
        if (impact != null && f.horizon) {
            moonImpact(buffer, f, impact, SkyFrame.progress(impact, partialTick));
        }
        ActiveEvent storm = f.active(CosmicEvent.ASTEROID_STORM);
        if (storm != null) {
            asteroidStorm(buffer, f, storm, SkyFrame.progress(storm, partialTick), many);
        }
        if (f.finale >= 0.0 && f.finale < 1.0) {
            debris(buffer, f);
        }
    }

    /**
     * Meteors that begin again and again, each time somewhere else.
     *
     * @param radiants number of points in the sky from which all meteors seem to come, -1 for none
     */
    private static void shower(BufferBuilder buffer, SkyFrame f, CosmicEvent event, float partialTick, int count, float seen, int radiants, double size) {
        ActiveEvent a = f.active(event);
        if (a == null || seen <= 0.02F) {
            return;
        }
        double seconds = (a.age() + partialTick) / 20.0;
        SplittableRandom common = new SplittableRandom(a.seed());
        double[] azimuth = {common.nextDouble(360.0), 0.0};
        azimuth[1] = azimuth[0] + 110.0 + common.nextDouble(100.0);
        float[][] tint = {COLORS[common.nextInt(3)], COLORS[3 + common.nextInt(2)]};
        for (int i = 0; i < count; i++) {
            SplittableRandom slot = new SplittableRandom(a.seed() * 31 + i);
            double period = radiants < 0 ? 4.0 + slot.nextDouble(7.0) : 1.4 + slot.nextDouble(2.4);
            double time = seconds + slot.nextDouble(period);
            long round = (long) (time / period);
            SplittableRandom r = new SplittableRandom(a.seed() ^ (round * 7919 + i * 104729L));
            double life = radiants < 0 ? 0.5 + r.nextDouble(1.1) : 0.35 + r.nextDouble(0.8);
            double t = (time - round * period) / life;
            if (t >= 1.0) {
                continue;
            }
            Vector3f start;
            Vector3f towards;
            float[] color;
            if (radiants < 0) {
                start = Sprites.f(PlanetPath.direction(r.nextDouble(360.0), 22.0 + r.nextDouble(60.0)));
                double turn = r.nextDouble(Math.PI * 2.0);
                Sprites.Frame frame = Sprites.Frame.of(start);
                double way = 0.30 + r.nextDouble(0.55);
                towards = frame.at(Math.cos(turn) * way, Math.sin(turn) * way);
                color = COLORS[r.nextInt(COLORS.length)];
            } else {
                int which = i % radiants;
                Sprites.Frame frame = Sprites.Frame.of(Sprites.f(PlanetPath.direction(azimuth[which], which == 0 ? 58.0 : 38.0)));
                double turn = r.nextDouble(Math.PI * 2.0);
                double from = 0.15 + r.nextDouble(1.1);
                double to = from + 0.18 + r.nextDouble(0.4) * (0.5 + from);
                start = frame.at(Math.cos(turn) * from, Math.sin(turn) * from);
                towards = frame.at(Math.cos(turn) * to, Math.sin(turn) * to);
                color = r.nextInt(5) == 0 ? COLORS[r.nextInt(COLORS.length)] : tint[which];
            }
            double head = Smooth.clamp(t * 1.15);
            double tail = Math.max(0.0, head - 0.5 - 0.2 * t) + Math.max(0.0, t - 0.8) * 1.5;
            float bright = (float) ((0.35 + 0.65 * r.nextDouble()) * Smooth.step(0.0, 0.12, t) * (1.0 - Smooth.step(0.72, 1.0, t)));
            streak(buffer, Sprites.METEOR, start, towards, Math.min(tail, head - 0.02), head,
                    (0.0045 + r.nextDouble(0.0060)) * size, 4, color, bright * seen * f.strength(event));
        }
    }

    private static void streak(BufferBuilder buffer, int kind, Vector3f from, Vector3f to, double tail, double head, double width, int segments, float[] c, float alpha) {
        Vector3f a = new Vector3f(from).lerp(to, (float) tail).normalize();
        Vector3f b = new Vector3f(from).lerp(to, (float) head).normalize();
        Sprites.streak(buffer, kind, a, b, width, segments, c[0], c[1], c[2], alpha);
    }

    /** Several comets share an event; some stay for all of it, others only for a while. */
    private static void comet(BufferBuilder buffer, ActiveEvent a, int index, double progress, float alpha) {
        SplittableRandom r = new SplittableRandom(a.seed() * 17 + index);
        double from = index == 0 ? 0.0 : r.nextDouble(0.65);
        double length = index == 0 ? 1.0 : 0.2 + r.nextDouble(0.5);
        double t = (progress - from) / length;
        if (t <= 0.0 || t >= 1.0) {
            return;
        }
        Vector3f start = Sprites.f(PlanetPath.direction(r.nextDouble(360.0), 28.0 + r.nextDouble(38.0)));
        Sprites.Frame frame = Sprites.Frame.of(start);
        double turn = r.nextDouble(-0.5, 0.5) + (r.nextBoolean() ? 0.0 : Math.PI);
        double way = 0.35 + r.nextDouble(0.6);
        Vector3f head = frame.at(Math.cos(turn) * way * t, Math.sin(turn) * way * t);
        double tail = way * t - (0.16 + r.nextDouble(0.24));
        Vector3f end = frame.at(Math.cos(turn) * tail, Math.sin(turn) * tail);
        float[] c = COLORS[r.nextInt(COLORS.length)];
        float show = alpha * (float) (Smooth.step(0.0, 0.15, t) * (1.0 - Smooth.step(0.85, 1.0, t)));
        double size = 0.6 + r.nextDouble(0.8);
        Sprites.streak(buffer, Sprites.COMET, end, head, 0.045 * size, 10, c[0], c[1], c[2], show);
        Sprites.spot(buffer, Sprites.GLOW, head, 0.028 * size, c[0], c[1], c[2], show);
    }

    private static void massiveComet(BufferBuilder buffer, ActiveEvent a, double t, float alpha) {
        SplittableRandom r = new SplittableRandom(a.seed());
        double side = r.nextBoolean() ? 1.0 : -1.0;
        double middle = r.nextDouble(360.0);
        // It crosses the sky in one great arc, its tail spread over a third of the horizon.
        Vector3f head = Sprites.f(PlanetPath.direction(middle + side * (62.0 * t - 12.0), 24.0 + 20.0 * Math.sin(Math.PI * (0.15 + 0.7 * t))));
        Vector3f end = Sprites.f(PlanetPath.direction(middle + side * (62.0 * t - 100.0), 46.0 - 6.0 * t));
        Sprites.streak(buffer, Sprites.COMET, end, head, 0.24, 28, 1.0F, 0.90F, 0.70F, alpha);
        Sprites.spot(buffer, Sprites.GLOW, head, 0.115, 0.72F, 0.90F, 1.0F, alpha);
        Sprites.spot(buffer, Sprites.GLOW, head, 0.045, 1.0F, 0.97F, 0.90F, alpha);
    }

    private static void fireball(BufferBuilder buffer, ActiveEvent a, double progress, float alpha) {
        SplittableRandom r = new SplittableRandom(a.seed());
        double middle = r.nextDouble(360.0);
        double side = r.nextBoolean() ? 1.0 : -1.0;
        Vector3f from = Sprites.f(PlanetPath.direction(middle - side * 38.0, 58.0));
        Vector3f to = Sprites.f(PlanetPath.direction(middle + side * 34.0, 17.0));
        double t = Smooth.clamp((progress - Fireball.ENTER) / (Fireball.BURST - Fireball.ENTER));
        float[] fire = {1.0F, 0.62F, 0.26F};
        if (t > 0.0) {
            // The trail keeps glowing for a while after the burst.
            float trail = alpha * (float) (1.0 - Smooth.step(Fireball.BURST + 0.05, 0.95, progress));
            streak(buffer, Sprites.METEOR, from, to, 0.0, Math.max(t, 0.03), 0.020 + 0.010 * progress, 16, new float[]{1.0F, 0.72F, 0.46F}, trail);
            streak(buffer, Sprites.METEOR, from, to, Math.max(0.0, t - 0.35), Math.max(t, 0.03), 0.030, 12, fire, trail);
        }
        if (t > 0.0 && t < 1.0) {
            Vector3f head = new Vector3f(from).lerp(to, (float) t).normalize();
            float flicker = 0.85F + 0.15F * Mth.sin((float) progress * 900.0F);
            float grown = (float) (0.35 + 0.65 * t);
            Sprites.spot(buffer, Sprites.GLOW, head, 0.16 * grown, 1.0F, 0.66F, 0.32F, alpha * flicker);
            Sprites.spot(buffer, Sprites.GLOW, head, 0.05 * grown, 1.0F, 0.95F, 0.85F, alpha);
        }
        double after = (progress - Fireball.BURST) / 0.30;
        if (after > 0.0 && after < 1.0) {
            float left = (float) (1.0 - after);
            Sprites.spot(buffer, Sprites.GLOW, to, 0.10 + 0.45 * Math.sqrt(after), 1.0F, 0.78F, 0.50F, alpha * left * left);
            Sprites.Frame frame = Sprites.Frame.of(to);
            for (int i = 0; i < 22; i++) {
                double turn = r.nextDouble(Math.PI * 2.0);
                double speed = 0.04 + r.nextDouble(0.17);
                double way = speed * (1.0 - Math.pow(1.0 - after, 2.5));
                double drop = 0.05 * after * after;
                Vector3f p = frame.at(Math.cos(turn) * way + side * 0.06 * after, Math.sin(turn) * way - drop);
                Vector3f q = frame.at(Math.cos(turn) * way * 0.55 + side * 0.03 * after, Math.sin(turn) * way * 0.55 - drop * 0.3);
                Sprites.streak(buffer, Sprites.METEOR, q, p, 0.006, 3, 1.0F, 0.70F, 0.34F, alpha * left);
            }
        }
    }

    /** Pieces circle around one planet; some of them drift away. The planet itself stays whole. */
    private static void fragments(BufferBuilder buffer, SkyFrame f, ActiveEvent a, double progress) {
        boolean blue = isBlueBreaking(a);
        double radius = blue ? f.planets.radiusA() : f.planets.radiusB();
        Sprites.Frame frame = Sprites.Frame.of(Sprites.f(blue ? f.planets.a() : f.planets.b()));
        SplittableRandom r = new SplittableRandom(a.seed());
        float alpha = f.strength(CosmicEvent.PLANETARY_FRAGMENTATION) * f.clear * (1.0F - 0.35F * f.daylight);
        for (int i = 0; i < 90; i++) {
            double turn = r.nextDouble(Math.PI * 2.0) + progress * r.nextDouble(0.1, 0.7);
            boolean drifts = r.nextInt(3) == 0;
            double away = 1.02 + 0.32 * Math.pow(r.nextDouble(), 2.0) + progress * (drifts ? r.nextDouble(0.35, 1.3) : r.nextDouble(0.12));
            double size = radius * (0.022 + 0.085 * Math.pow(r.nextDouble(), 3.0)) + 0.0025;
            float heat = (float) Smooth.clamp(1.15 - (away - 1.0) * 1.1);
            Sprites.spot(buffer, Sprites.ROCK, frame.at(Math.cos(turn) * away * radius, Math.sin(turn) * away * radius), size,
                    r.nextFloat(), heat, r.nextFloat(), alpha);
        }
        for (int i = 0; i < 26; i++) {
            double turn = r.nextDouble(Math.PI * 2.0) + progress * 0.4;
            double away = 1.0 + 0.30 * r.nextDouble() + progress * 0.25;
            Sprites.spot(buffer, Sprites.GLOW, frame.at(Math.cos(turn) * away * radius, Math.sin(turn) * away * radius),
                    0.008 + radius * 0.05, 1.0F, 0.55F, 0.22F, alpha * 0.8F);
        }
    }

    static boolean isBlueBreaking(ActiveEvent fragmentation) {
        return (fragmentation.seed() & 1L) == 0L;
    }

    private static void debris(BufferBuilder buffer, SkyFrame f) {
        float alpha = (float) FinaleTimeline.debris(f.finale) * Math.max(0.35F, f.clear);
        if (alpha <= 0.0F) {
            return;
        }
        double t = Smooth.clamp((f.finale - FinaleTimeline.BLAST) / (1.0 - FinaleTimeline.BLAST));
        Sprites.Frame frame = Sprites.Frame.of(Sprites.f(f.planets.middle()));
        double radius = f.planets.radiusA();
        SplittableRandom r = new SplittableRandom(77L);
        for (int i = 0; i < 230; i++) {
            double turn = r.nextDouble(Math.PI * 2.0);
            double speed = 0.25 + 1.9 * Math.pow(r.nextDouble(), 1.5);
            double away = radius * (0.15 + 0.5 * r.nextDouble()) + speed * (1.0 - Math.pow(1.0 - t, 2.2));
            double size = radius * (0.006 + 0.055 * Math.pow(r.nextDouble(), 4.0));
            float heat = (float) Smooth.clamp(1.25 - t * r.nextDouble(0.7, 1.5));
            float shape = r.nextFloat();
            float spin = r.nextFloat();
            if (away > 2.4) {
                continue;
            }
            Vector3f at = frame.at(Math.cos(turn) * away, Math.sin(turn) * away);
            if (i % 3 == 0) {
                Vector3f behind = frame.at(Math.cos(turn) * (away - 0.10 - 0.16 * speed * (1.0 - t)), Math.sin(turn) * (away - 0.10 - 0.16 * speed * (1.0 - t)));
                Sprites.streak(buffer, Sprites.METEOR, behind, at, 0.003 + size * 0.8, 4, 1.0F, 0.56F, 0.22F, alpha * heat);
            }
            Sprites.spot(buffer, Sprites.ROCK, at, size, shape, heat, spin, alpha);
        }
    }
}
