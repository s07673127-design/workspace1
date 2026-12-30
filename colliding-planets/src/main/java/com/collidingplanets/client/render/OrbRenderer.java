package com.collidingplanets.client.render;

import com.collidingplanets.client.SkyFrame;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.sky.PlanetPath;
import com.collidingplanets.sky.Smooth;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Vector3f;

import java.util.SplittableRandom;

/** The round visitors: the seventeen worlds of the alignment, the moon, and the body in front of the sun. */
final class OrbRenderer {
    /** Radius of the bright middle of the vanilla sun. */
    private static final double SUN = Math.toRadians(4.4);
    private static final double MOON = Math.toRadians(4.2);
    private static final Vector3f NORTH_SOUTH = new Vector3f(0.0F, 0.0F, 1.0F);

    /**
     * @param size apparent radius in degrees
     * @param air  colour and strength of the atmosphere. Living worlds have thick blue, violet or green air.
     */
    private record World(double size, float airR, float airG, float airB, float air, boolean ring) {
        /** Share of the line, so that large worlds and rings do not cover their neighbours. */
        double room() {
            return size * (ring ? 2.5 : 1.15) + 0.9;
        }
    }

    /** In the order of the maps in worlds.png. The numbers 0, 5, 11 and 16 have oceans, plants and clouds. */
    private static final World[] WORLDS = {
            new World(2.3, 0.35F, 0.65F, 1.0F, 1.0F, false), new World(4.6, 1.0F, 0.82F, 0.58F, 0.55F, true),
            new World(1.7, 1.0F, 0.70F, 0.40F, 0.45F, false), new World(1.4, 0.70F, 0.90F, 1.0F, 0.40F, false),
            new World(1.6, 1.0F, 0.35F, 0.10F, 0.80F, false), new World(2.6, 0.70F, 0.45F, 1.0F, 1.0F, false),
            new World(3.9, 0.35F, 0.60F, 1.0F, 0.60F, false), new World(0.9, 0.0F, 0.0F, 0.0F, 0.0F, false),
            new World(2.0, 0.30F, 0.85F, 1.0F, 0.90F, false), new World(2.4, 0.85F, 0.95F, 0.35F, 1.0F, false),
            new World(4.2, 1.0F, 0.60F, 0.80F, 0.55F, true), new World(2.5, 0.30F, 1.0F, 0.80F, 1.0F, false),
            new World(1.5, 1.0F, 0.50F, 0.35F, 0.40F, false), new World(1.1, 0.85F, 0.80F, 1.0F, 0.30F, false),
            new World(0.8, 0.0F, 0.0F, 0.0F, 0.0F, false), new World(3.5, 1.0F, 0.95F, 0.70F, 0.50F, true),
            new World(2.2, 0.40F, 0.72F, 1.0F, 1.0F, false)};

    private OrbRenderer() {
    }

    static void drawAlignment(SkyFrame f, float partialTick, float pixelSize, Vector3f behind) {
        ActiveEvent a = f.active(CosmicEvent.PLANETARY_ALIGNMENT);
        if (a == null || SkyShaders.orb == null) {
            return;
        }
        double progress = SkyFrame.progress(a, partialTick);
        double lined = Smooth.step(0.08, 0.42, progress) * (1.0 - Smooth.step(0.80, 1.0, progress));
        SplittableRandom r = new SplittableRandom(a.seed());
        float alpha = f.strength(CosmicEvent.PLANETARY_ALIGNMENT) * f.clear * (1.0F - 0.6F * f.daylight);
        double whole = 0.0;
        for (World w : WORLDS) {
            whole += w.room();
        }
        double before = 0.0;
        for (int i = 0; i < WORLDS.length; i++) {
            World world = WORLDS[i];
            // The line runs over the southern sky, where the two great planets are not in the way.
            double t = (before + world.room() / 2.0) / whole;
            before += world.room();
            double azimuth = 108.0 + 144.0 * t + (r.nextDouble() - 0.5) * 24.0 * (1.0 - lined);
            double height = 17.0 + 34.0 * Math.sin(Math.PI * t) + (r.nextDouble() - 0.5) * 34.0 * (1.0 - lined);
            Vector3f direction = Sprites.f(PlanetPath.direction(azimuth, Math.max(9.0, height)));
            Sprites.Frame frame = Sprites.Frame.of(direction);
            float glow = (float) (0.8 + 0.8 * lined);
            draw(f, frame, Math.toRadians(world.size), i, lightFor(f, direction), new float[]{world.airR, world.airG, world.airB, Math.min(1.0F, world.air * glow)},
                    world.ring, null, alpha, (float) (f.seconds * (0.02 + 0.01 * (i % 4)) + i), pixelSize, behind);
        }
    }

    static Sprites.Frame moonFrame(SkyFrame f) {
        return Sprites.Frame.of(new Vector3f(f.sun).negate(), NORTH_SOUTH);
    }

    /** The moon also draws near before the asteroid hits it. */
    static double moonRadius(SkyFrame f) {
        return MOON * (1.0 + 2.6 * f.strength(CosmicEvent.CLOSE_MOON) + 1.5 * f.strength(CosmicEvent.MOON_IMPACT));
    }

    /** Our own moon covers the flat vanilla one while it is close or eclipsed. */
    static void drawMoon(SkyFrame f, float partialTick, float pixelSize, Vector3f behind) {
        float close = f.strength(CosmicEvent.CLOSE_MOON);
        float struck = f.strength(CosmicEvent.MOON_IMPACT);
        ActiveEvent eclipse = f.active(CosmicEvent.LUNAR_ECLIPSE);
        float dark = f.strength(CosmicEvent.LUNAR_ECLIPSE);
        if (close + dark + struck <= 0.0F || !f.horizon || SkyShaders.orb == null) {
            return;
        }
        Vector3f direction = new Vector3f(f.sun).negate();
        Sprites.Frame frame = Sprites.Frame.of(direction, NORTH_SOUTH);
        double phase = Minecraft.getInstance().level.getMoonPhase() * Math.PI / 4.0;
        // An eclipse needs a full moon, so the shadow of the phase draws back first.
        double turned = phase > Math.PI ? phase - Math.PI * 2.0 : phase;
        turned *= 1.0 - Math.max(dark, struck);
        Vector3f light = new Vector3f((float) Math.sin(turned), 0.12F, (float) Math.cos(turned)).normalize();
        float[] shade = null;
        if (eclipse != null) {
            float x = (float) ((0.5 - SkyFrame.progress(eclipse, partialTick)) * 2.0 * 3.1);
            shade = new float[]{x, x * 0.22F, 1.65F, dark};
        }
        double radius = moonRadius(f);
        draw(f, frame, radius, 17, light, new float[]{0.80F, 0.86F, 1.0F, 0.12F + 0.20F * close}, false, shade,
                Math.max(Math.max(close, dark), Math.min(1.0F, struck * 3.0F)) * f.clear, (float) Math.PI * 1.5F, pixelSize, behind);
    }

    /** Sunlight on a body in this direction. Bodies high in the night sky are always seen at least half lit. */
    static Vector3f lightFor(SkyFrame f, Vector3f direction) {
        return new Vector3f(f.sun).sub(new Vector3f(direction).mul(0.85F)).normalize();
    }

    private static void draw(SkyFrame f, Sprites.Frame frame, double radius, int map, Vector3f light, float[] air, boolean ring, float[] shade,
                             float alpha, float spin, float pixelSize, Vector3f behind) {
        ShaderInstance shader = SkyShaders.orb;
        RenderSystem.setShaderTexture(0, SurfaceMap.id(SurfaceMap.WORLDS));
        shader.safeGetUniform("Tile").set((float) (map % 4), (float) (map / 4));
        shader.safeGetUniform("Light").set(map == 17 ? light : frame.local(light));
        shader.safeGetUniform("AirColor").set(air[0], air[1], air[2], air[3]);
        shader.safeGetUniform("Ring").set(air[0] * 0.9F, air[1] * 0.9F, air[2] * 0.9F, ring ? 1.0F : 0.0F);
        shader.safeGetUniform("Shade").set(shade == null ? new float[4] : shade);
        shader.safeGetUniform("View").set(f.daylight, alpha, spin, (float) (radius / pixelSize));
        shader.safeGetUniform("Behind").set(behind);
        shader.safeGetUniform("Horizon").set(f.horizon ? 1.0F : 0.0F);
        quad(shader, frame, radius, ring ? 2.6F : 1.7F);
    }

    static void drawSolarEclipse(SkyFrame f, float partialTick, Vector3f behind) {
        ActiveEvent a = f.active(CosmicEvent.SOLAR_ECLIPSE);
        if (a == null || !f.horizon || SkyShaders.eclipse == null) {
            return;
        }
        float x = (float) SkyFrame.offset(SkyFrame.progress(a, partialTick));
        ShaderInstance shader = SkyShaders.eclipse;
        shader.safeGetUniform("Disc").set(x, x * 0.3F, 1.45F, f.strength(CosmicEvent.SOLAR_ECLIPSE) * f.clear);
        shader.safeGetUniform("Covered").set(f.sunCovered);
        shader.safeGetUniform("Behind").set(behind);
        shader.safeGetUniform("Time").set((float) f.seconds);
        quad(shader, Sprites.Frame.of(new Vector3f(f.sun), NORTH_SOUTH), SUN, 7.0F);
    }

    private static void quad(ShaderInstance shader, Sprites.Frame frame, double radius, float reach) {
        RenderSystem.setShader(() -> shader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        Sprites.disc(buffer, frame, radius, reach);
        BufferUploader.drawWithShader(buffer.end());
    }
}
