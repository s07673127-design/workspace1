package com.endcataclysm.client.render;

import com.endcataclysm.client.ClientEventState;
import com.endcataclysm.client.particle.ParticleSpawner;
import com.endcataclysm.client.sound.SoundDirector;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.registry.ModParticles;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Branching purple bolts. Pure geometry: there is no entity and no gameplay effect behind them. */
public final class LightningRenderer {
    private static final int LIFETIME = 16;
    private static final int MAX_BOLTS = 12;
    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static final Vector3f DIRECTION = new Vector3f();

    private LightningRenderer() {
    }

    public static void clear() {
        BOLTS.clear();
    }

    public static void strike(ClientLevel level, double x, double y, double z, long seed) {
        if (BOLTS.size() >= MAX_BOLTS) {
            BOLTS.remove(0);
        }
        BOLTS.add(new Bolt(x, y, z, seed));
        SoundDirector.playThunder(x, y + 25.0, z);
        RandomSource random = level.random;
        for (int i = (int) (24 * Math.min(1.5F, ParticleSpawner.density())); i > 0; i--) {
            level.addParticle(i % 6 == 0 ? ModParticles.ENERGY_ARC.get() : ModParticles.QUAKE_EMBER.get(),
                    x + (random.nextDouble() - 0.5) * 2.0, y + 0.3, z + (random.nextDouble() - 0.5) * 2.0,
                    (random.nextDouble() - 0.5) * 0.5, 0.1 + random.nextDouble() * 0.4,
                    (random.nextDouble() - 0.5) * 0.5);
        }
    }

    public static void tick() {
        BOLTS.removeIf(bolt -> ++bolt.age >= LIFETIME);
    }

    /** Light the current bolts cast on clouds and fog, 0..1. */
    public static float skyFlash(float partialTick) {
        float flash = 0.0F;
        for (Bolt bolt : BOLTS) {
            flash = Math.max(flash, bolt.light(partialTick));
        }
        return flash;
    }

    /** Like {@link #skyFlash}, but only for bolts close enough to be felt. */
    public static float nearbyFlash(float partialTick) {
        float flash = 0.0F;
        if (!BOLTS.isEmpty()) {
            Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            for (Bolt bolt : BOLTS) {
                double distance = Math.sqrt(camera.distanceToSqr(bolt.x, camera.y, bolt.z));
                flash = Math.max(flash, bolt.light(partialTick) * (float) Mth.clamp(1.0 - distance / 110.0, 0.0, 1.0));
            }
        }
        return flash;
    }

    static void addSkyGlow(BufferBuilder builder, Matrix4f pose, Vec3 camera, float partialTick, float strength) {
        for (Bolt bolt : BOLTS) {
            float light = bolt.light(partialTick) * strength;
            DIRECTION.set((float) (bolt.x - camera.x), (float) (bolt.y + 80.0 - camera.y), (float) (bolt.z - camera.z))
                    .normalize();
            RenderUtil.skySprite(builder, pose, DIRECTION, 90.0F, 85.0F, 0.0F,
                    0.50F * light, 0.26F * light, 0.80F * light);
        }
    }

    public static void render(Matrix4f pose, float partialTick, Camera camera) {
        if (BOLTS.isEmpty()) {
            return;
        }
        Vec3 origin = camera.getPosition();
        RenderUtil.beginEffects();
        RenderSystem.enableDepthTest();
        RenderUtil.screenBlend();
        BufferBuilder builder = RenderUtil.beginColored();
        for (Bolt bolt : BOLTS) {
            bolt.addTo(builder, pose, origin, bolt.light(partialTick));
        }
        RenderUtil.draw(builder);
        RenderUtil.endEffects();
    }

    private static final class Bolt {
        private static final int TRUNK_STEPS = 32;
        private static final Vector3f SIDE_FROM = new Vector3f();
        private static final Vector3f SIDE_TO = new Vector3f();

        private final double x;
        private final double y;
        private final double z;
        /** Both end points relative to the impact, the width, and the bolt's direction at both ends. */
        private final List<float[]> segments = new ArrayList<>();
        private int age;

        private Bolt(double x, double y, double z, long seed) {
            this.x = x;
            this.y = y;
            this.z = z;
            RandomSource random = RandomSource.create(seed);
            float height = 115.0F + random.nextFloat() * 35.0F;
            float[][] trunk = path(random, (random.nextFloat() - 0.5F) * 60.0F, height,
                    (random.nextFloat() - 0.5F) * 60.0F, 0.0F, 0.0F, 0.0F, TRUNK_STEPS, 16.0F);
            addPath(trunk, 1.0F, 1.0F);
            int branches = 4 + random.nextInt(4);
            for (int i = 0; i < branches; i++) {
                float[] root = trunk[3 + random.nextInt(TRUNK_STEPS * 2 / 3)];
                float reach = 14.0F + random.nextFloat() * 30.0F;
                float angle = random.nextFloat() * Mth.TWO_PI;
                float[][] branch = path(random, root[0], root[1], root[2], root[0] + Mth.cos(angle) * reach,
                        Math.max(6.0F, root[1] - reach * (0.4F + random.nextFloat())),
                        root[2] + Mth.sin(angle) * reach, 8, 6.0F);
                addPath(branch, 0.55F, 0.1F);
            }
        }

        /** Midpoint displacement between two points; {@code steps} is a power of two. */
        private static float[][] path(RandomSource random, float x1, float y1, float z1, float x2, float y2, float z2,
                                      int steps, float displacement) {
            float[][] points = new float[steps + 1][];
            points[0] = new float[]{x1, y1, z1};
            points[steps] = new float[]{x2, y2, z2};
            float amount = displacement;
            for (int span = steps; span > 1; span /= 2) {
                for (int i = 0; i < steps; i += span) {
                    float[] a = points[i];
                    float[] b = points[i + span];
                    points[i + span / 2] = new float[]{
                            (a[0] + b[0]) * 0.5F + (random.nextFloat() - 0.5F) * amount,
                            (a[1] + b[1]) * 0.5F + (random.nextFloat() - 0.5F) * amount * 0.3F,
                            (a[2] + b[2]) * 0.5F + (random.nextFloat() - 0.5F) * amount};
                }
                amount *= 0.56F;
            }
            return points;
        }

        private void addPath(float[][] points, float startWidth, float endWidth) {
            int last = points.length - 1;
            for (int i = 0; i < last; i++) {
                float[] from = points[i];
                float[] to = points[i + 1];
                // Neighbouring segments share the direction at their joint, so the beam bends without gaps.
                float[] before = points[Math.max(0, i - 1)];
                float[] after = points[Math.min(last, i + 2)];
                segments.add(new float[]{from[0], from[1], from[2], to[0], to[1], to[2],
                        Mth.lerp(i / (float) last, startWidth, endWidth),
                        to[0] - before[0], to[1] - before[1], to[2] - before[2],
                        after[0] - from[0], after[1] - from[1], after[2] - from[2]});
            }
        }

        /** A bright stroke, one weaker return stroke, then afterglow. A single soft pulse with reduced flashes. */
        private float light(float partialTick) {
            float time = age + partialTick;
            if (ClientConfig.REDUCE_FLASHES.get()) {
                return 0.35F * Mth.sin(Mth.clamp(time / LIFETIME, 0.0F, 1.0F) * Mth.PI);
            }
            float first = (float) Math.exp(-time * 0.42F);
            float second = time < 5.0F ? 0.0F : 0.75F * (float) Math.exp(-(time - 5.0F) * 0.34F);
            return Math.min(1.0F, Math.max(first, second)) * Mth.clamp((LIFETIME - time) / 4.0F, 0.0F, 1.0F);
        }

        private void addTo(BufferBuilder builder, Matrix4f pose, Vec3 camera, float light) {
            float ox = (float) (x - camera.x);
            float oy = (float) (y - camera.y);
            float oz = (float) (z - camera.z);
            float distance = Mth.sqrt(ox * ox + oz * oz);
            // Keep far bolts visible: they get wider with distance, but dimmer in the haze.
            float scale = 1.0F + distance / 90.0F;
            float haze = light * Mth.clamp(1.25F - distance / 420.0F, 0.2F, 1.0F);
            for (float[] s : segments) {
                float brightness = haze * (0.45F + 0.55F * s[6]);
                quadStrip(builder, pose, ox, oy, oz, s, 1.9F * s[6] * scale, 0.46F * brightness, 0.16F * brightness, 0.80F * brightness);
                quadStrip(builder, pose, ox, oy, oz, s, 0.30F * s[6] * scale, brightness, 0.85F * brightness, brightness);
            }
        }

        /** Vector of the given length, perpendicular to both the bolt and the line of sight. */
        private static void side(Vector3f result, float dx, float dy, float dz, float x, float y, float z, float width) {
            result.set(dy * z - dz * y, dz * x - dx * z, dx * y - dy * x);
            result.mul(width / Math.max(1.0E-4F, result.length()));
        }

        /** Two quads from a bright axis to black edges give a soft beam without any texture. */
        private static void quadStrip(BufferBuilder builder, Matrix4f pose, float ox, float oy, float oz, float[] s,
                                      float width, float r, float g, float b) {
            float x1 = ox + s[0];
            float y1 = oy + s[1];
            float z1 = oz + s[2];
            float x2 = ox + s[3];
            float y2 = oy + s[4];
            float z2 = oz + s[5];
            side(SIDE_FROM, s[7], s[8], s[9], x1, y1, z1, width);
            side(SIDE_TO, s[10], s[11], s[12], x2, y2, z2, width);
            for (int side = -1; side <= 1; side += 2) {
                builder.vertex(pose, x1, y1, z1).color(r, g, b, 1.0F).endVertex();
                builder.vertex(pose, x1 + SIDE_FROM.x * side, y1 + SIDE_FROM.y * side, z1 + SIDE_FROM.z * side).color(0.0F, 0.0F, 0.0F, 1.0F).endVertex();
                builder.vertex(pose, x2 + SIDE_TO.x * side, y2 + SIDE_TO.y * side, z2 + SIDE_TO.z * side).color(0.0F, 0.0F, 0.0F, 1.0F).endVertex();
                builder.vertex(pose, x2, y2, z2).color(r, g, b, 1.0F).endVertex();
            }
        }
    }
}
