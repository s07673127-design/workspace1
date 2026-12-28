package com.endcataclysm.client.render;

import com.endcataclysm.client.ClientEventState;
import com.endcataclysm.client.particle.ParticleSpawner;
import com.endcataclysm.client.sound.SoundDirector;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.registry.ModParticles;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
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

    public static void render(PoseStack poseStack, float partialTick, Camera camera) {
        if (BOLTS.isEmpty()) {
            return;
        }
        Matrix4f pose = poseStack.last().pose();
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

        private final double x;
        private final double y;
        private final double z;
        /** x1 y1 z1 x2 y2 z2 width, relative to the point of impact. */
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
            for (int i = 0; i < points.length - 1; i++) {
                float width = Mth.lerp(i / (float) (points.length - 1), startWidth, endWidth);
                segments.add(new float[]{points[i][0], points[i][1], points[i][2],
                        points[i + 1][0], points[i + 1][1], points[i + 1][2], width});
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

        /** Two quads from a bright axis to black edges give a soft beam without any texture. */
        private static void quadStrip(BufferBuilder builder, Matrix4f pose, float ox, float oy, float oz, float[] s,
                                      float width, float r, float g, float b) {
            float x1 = ox + s[0];
            float y1 = oy + s[1];
            float z1 = oz + s[2];
            float x2 = ox + s[3];
            float y2 = oy + s[4];
            float z2 = oz + s[5];
            float dx = x2 - x1;
            float dy = y2 - y1;
            float dz = z2 - z1;
            float sx = dy * z1 - dz * y1;
            float sy = dz * x1 - dx * z1;
            float sz = dx * y1 - dy * x1;
            float length = Mth.sqrt(sx * sx + sy * sy + sz * sz);
            if (length < 1.0E-4F) {
                return;
            }
            sx *= width / length;
            sy *= width / length;
            sz *= width / length;
            for (int side = -1; side <= 1; side += 2) {
                builder.vertex(pose, x1, y1, z1).color(r, g, b, 1.0F).endVertex();
                builder.vertex(pose, x1 + sx * side, y1 + sy * side, z1 + sz * side).color(0.0F, 0.0F, 0.0F, 1.0F).endVertex();
                builder.vertex(pose, x2 + sx * side, y2 + sy * side, z2 + sz * side).color(0.0F, 0.0F, 0.0F, 1.0F).endVertex();
                builder.vertex(pose, x2, y2, z2).color(r, g, b, 1.0F).endVertex();
            }
        }
    }
}
