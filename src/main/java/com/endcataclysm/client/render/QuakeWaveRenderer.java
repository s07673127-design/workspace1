package com.endcataclysm.client.render;

import com.endcataclysm.client.ClientEventState;
import com.endcataclysm.client.sound.SoundDirector;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.registry.ModSounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Rings of energy that run over the terrain. They follow the height map, which is read once per tick (never per frame)
 * and only ever read.
 */
public final class QuakeWaveRenderer {
    private static final float SPEED = 0.85F;
    private static final float MAX_RADIUS = 110.0F;
    private static final float TRAIL = 3.6F;
    private static final int ROWS = 3;
    private static final int REGION = 128;
    private static final List<Wave> WAVES = new ArrayList<>();

    private QuakeWaveRenderer() {
    }

    public static void clear() {
        WAVES.clear();
    }

    public static void tick(Minecraft minecraft, ClientLevel level) {
        ActiveEndEvent event = ClientEventState.event(EndEventType.END_QUAKE);
        if (event != null && ClientEventState.intensity(EndEventType.END_QUAKE, 1.0F) > 0.15F) {
            int age = (int) ClientEventState.age(EndEventType.END_QUAKE, 1.0F);
            int interval = switch (event.quakeSeverity()) {
                case MINOR -> 95;
                case MODERATE -> 65;
                case SEVERE -> 42;
            };
            int number = age / interval;
            if (number != (int) ClientEventState.age(EndEventType.END_QUAKE, 0.0F) / interval) {
                spawn(minecraft, event, number);
            }
        }
        if (!WAVES.isEmpty()) {
            WAVES.removeIf(wave -> wave.tick(level));
        }
    }

    /** The epicentre depends on seed, wave number and region, so players standing together see the same waves. */
    private static void spawn(Minecraft minecraft, ActiveEndEvent event, int number) {
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        int regionX = Mth.floorDiv(Mth.floor(camera.x), REGION);
        int regionZ = Mth.floorDiv(Mth.floor(camera.z), REGION);
        RandomSource random = RandomSource.create(
                event.seed() ^ number * 0x9E3779B97F4A7C15L ^ regionX * 341873128712L ^ regionZ * 132897987541L);
        double x = (regionX + 0.2 + random.nextDouble() * 0.6) * REGION;
        double z = (regionZ + 0.2 + random.nextDouble() * 0.6) * REGION;
        float power = event.quakeSeverity().particles();
        WAVES.add(new Wave(x, z, power, RenderUtil.simplified() ? 48 : 128));
        SoundDirector.playEverywhere(minecraft, ModSounds.QUAKE_WAVE.get(), 0.35F + 0.5F * power,
                0.85F + random.nextFloat() * 0.25F);
    }

    public static void render(PoseStack poseStack, float partialTick, Camera camera) {
        if (WAVES.isEmpty()) {
            return;
        }
        RenderUtil.beginEffects();
        RenderSystem.enableDepthTest();
        RenderUtil.screenBlend();
        BufferBuilder builder = RenderUtil.beginColored();
        Matrix4f pose = poseStack.last().pose();
        for (Wave wave : WAVES) {
            wave.addTo(builder, pose, camera.getPosition(), partialTick);
        }
        RenderUtil.draw(builder);
        RenderUtil.endEffects();
    }

    private static final class Wave {
        private final double x;
        private final double z;
        private final float power;
        private final int segments;
        private final float[] cos;
        private final float[] sin;
        /** Ground height per row and segment for this tick and the one before; NaN above the void. */
        private float[] heights;
        private float[] previousHeights;
        private float radius = 1.0F;
        private float previousRadius = 1.0F;

        private Wave(double x, double z, float power, int segments) {
            this.x = x;
            this.z = z;
            this.power = power;
            this.segments = segments;
            this.cos = new float[segments];
            this.sin = new float[segments];
            for (int i = 0; i < segments; i++) {
                cos[i] = Mth.cos(Mth.TWO_PI * i / segments);
                sin[i] = Mth.sin(Mth.TWO_PI * i / segments);
            }
            this.heights = new float[segments * ROWS];
            this.previousHeights = new float[segments * ROWS];
            Arrays.fill(heights, Float.NaN);
        }

        private boolean tick(ClientLevel level) {
            previousRadius = radius;
            radius += SPEED;
            float[] swap = previousHeights;
            previousHeights = heights;
            heights = swap;
            int floor = level.getMinBuildHeight();
            for (int row = 0; row < ROWS; row++) {
                float r = Math.max(0.0F, radius - row * TRAIL);
                for (int i = 0; i < segments; i++) {
                    int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            Mth.floor(x + cos[i] * r), Mth.floor(z + sin[i] * r));
                    heights[row * segments + i] = height <= floor ? Float.NaN : height;
                }
            }
            return radius >= MAX_RADIUS;
        }

        private float height(int row, int segment, float partialTick) {
            float now = heights[row * segments + segment];
            float before = previousHeights[row * segments + segment];
            // Glide over steps, but do not smear across cliffs or out of the void.
            return Math.abs(now - before) <= 3.0F ? Mth.lerp(partialTick, before, now) : now;
        }

        private void addTo(BufferBuilder builder, Matrix4f pose, Vec3 camera, float partialTick) {
            float r = Mth.lerp(partialTick, previousRadius, radius);
            float life = r / MAX_RADIUS;
            float light = (0.5F + 0.5F * power) * Mth.clamp(life * 12.0F, 0.0F, 1.0F) * (1.0F - life * life);
            float crest = 1.0F + 2.0F * power;
            float ox = (float) (x - camera.x);
            float oy = (float) -camera.y + 0.07F;
            float oz = (float) (z - camera.z);
            for (int i = 0; i < segments; i++) {
                int next = (i + 1) % segments;
                float h0 = height(0, i, partialTick);
                float h1 = height(0, next, partialTick);
                if (Math.abs(h0 - h1) <= 4.0F) {
                    // Upright crest, brightest at the ground.
                    float ax = ox + cos[i] * r;
                    float az = oz + sin[i] * r;
                    float bx = ox + cos[next] * r;
                    float bz = oz + sin[next] * r;
                    vertex(builder, pose, ax, oy + h0, az, light * 0.9F);
                    vertex(builder, pose, ax, oy + h0 + crest, az, 0.0F);
                    vertex(builder, pose, bx, oy + h1 + crest, bz, 0.0F);
                    vertex(builder, pose, bx, oy + h1, bz, light * 0.9F);
                }
                for (int row = 0; row < ROWS - 1; row++) {
                    float a = height(row, i, partialTick);
                    float b = height(row, next, partialTick);
                    float c = height(row + 1, next, partialTick);
                    float d = height(row + 1, i, partialTick);
                    // Comparisons with NaN are false, which also drops every quad touching the void.
                    if (Math.max(Math.max(a, b), Math.max(c, d)) - Math.min(Math.min(a, b), Math.min(c, d)) <= 3.0F) {
                        float outer = Math.max(0.0F, r - row * TRAIL);
                        float inner = Math.max(0.0F, r - (row + 1) * TRAIL);
                        float outerLight = light * (row == 0 ? 0.9F : 0.35F);
                        float innerLight = row == 0 ? light * 0.35F : 0.0F;
                        vertex(builder, pose, ox + cos[i] * outer, oy + a, oz + sin[i] * outer, outerLight);
                        vertex(builder, pose, ox + cos[next] * outer, oy + b, oz + sin[next] * outer, outerLight);
                        vertex(builder, pose, ox + cos[next] * inner, oy + c, oz + sin[next] * inner, innerLight);
                        vertex(builder, pose, ox + cos[i] * inner, oy + d, oz + sin[i] * inner, innerLight);
                    }
                }
            }
        }

        private static void vertex(BufferBuilder builder, Matrix4f pose, float x, float y, float z, float light) {
            builder.vertex(pose, x, y, z).color(0.72F * light, 0.26F * light, light, 1.0F).endVertex();
        }
    }
}
