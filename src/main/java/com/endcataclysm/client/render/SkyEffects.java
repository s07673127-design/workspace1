package com.endcataclysm.client.render;

import com.endcataclysm.EndCataclysm;
import com.endcataclysm.client.ClientEventState;
import com.endcataclysm.client.particle.ParticleSpawner;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.SupernovaTimeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Everything drawn between the vanilla (or modded) End sky and the terrain. The original sky is left in place and only
 * covered with translucent layers.
 */
public final class SkyEffects {
    private static final ResourceLocation AURORA = EndCataclysm.id("textures/environment/aurora.png");
    private static final ResourceLocation CLOUDS = EndCataclysm.id("textures/environment/storm_clouds.png");
    private static final ResourceLocation GLOW = EndCataclysm.id("textures/environment/glow.png");
    private static final ResourceLocation STAR = EndCataclysm.id("textures/environment/star.png");
    private static final ResourceLocation RAYS = EndCataclysm.id("textures/environment/rays.png");
    private static final ResourceLocation RING = EndCataclysm.id("textures/environment/shock_ring.png");
    private static final ResourceLocation NEBULA = EndCataclysm.id("textures/environment/nebula.png");

    private static final int DOME_COLUMNS = 24;
    private static final int DOME_ROWS = 14;
    private static final float DOME_RADIUS = 100.0F;
    /** Unit vectors of the dome grid, [row][column] flattened, computed once. */
    private static final float[] DOME = buildDome();

    private static final int SPARKS = 220;
    private static final float[] SPARK_DATA = new float[SPARKS * 4];
    private static final Vector3f STAR_DIRECTION = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final Vector3f SCRATCH = new Vector3f();
    private static boolean starReady;
    private static long starSeed;

    private SkyEffects() {
    }

    public static void render(PoseStack poseStack, float partialTick, Camera camera) {
        Matrix4f pose = poseStack.last().pose();
        RenderUtil.beginEffects();
        RenderSystem.disableDepthTest();

        float fog = ClientEventState.intensity(EndEventType.END_FOG, partialTick);
        float rain = ClientEventState.intensity(EndEventType.END_RAIN, partialTick);
        float wind = ClientEventState.intensity(EndEventType.END_WIND, partialTick);
        float aurora = ClientEventState.intensity(EndEventType.END_AURORA, partialTick);
        float storm = ClientEventState.intensity(EndEventType.END_STORM, partialTick);
        float nova = ClientEventState.intensity(EndEventType.SUPERNOVA, partialTick);

        if (nova > 0.0F) {
            renderSupernovaBackdrop(pose, partialTick, nova);
        }
        if (aurora > 0.0F) {
            renderAurora(pose, partialTick, aurora);
        }
        if (nova > 0.0F) {
            renderSupernova(pose, partialTick, nova);
        }
        if (rain > 0.0F) {
            dome(pose, FogEffects.RAIN, rain * 0.62F, rain * 0.75F);
            renderClouds(pose, partialTick, rain * 0.35F, 0.35F, 0.34F, 0.18F, 0.52F);
        }
        if (wind > 0.0F) {
            dome(pose, FogEffects.WIND, wind * 0.30F, wind * 0.6F);
            renderClouds(pose, partialTick, wind * 0.42F, 2.2F, 0.32F, 0.24F, 0.48F);
        }
        if (storm > 0.0F) {
            renderStorm(pose, partialTick, storm, camera);
        }
        if (fog > 0.0F) {
            dome(pose, FogEffects.FOG, fog * 0.86F, fog);
        }
        RenderUtil.endEffects();
    }

    // ---- shared layers ---------------------------------------------------------------------------------------------

    private static float[] buildDome() {
        float[] vertices = new float[(DOME_ROWS + 1) * (DOME_COLUMNS + 1) * 3];
        int index = 0;
        for (int row = 0; row <= DOME_ROWS; row++) {
            float elevation = Mth.PI * row / DOME_ROWS - Mth.HALF_PI;
            for (int column = 0; column <= DOME_COLUMNS; column++) {
                float azimuth = Mth.TWO_PI * column / DOME_COLUMNS;
                vertices[index++] = Mth.cos(elevation) * Mth.cos(azimuth);
                vertices[index++] = Mth.sin(elevation);
                vertices[index++] = Mth.cos(elevation) * Mth.sin(azimuth);
            }
        }
        return vertices;
    }

    /** Covers the sky. From the horizon down it takes the exact fog colour so that terrain dissolves seamlessly. */
    private static void dome(Matrix4f pose, float[] zenith, float zenithAlpha, float horizonAlpha) {
        RenderUtil.alphaBlend();
        float[] horizon = FogEffects.currentColor();
        BufferBuilder builder = RenderUtil.beginColored();
        for (int row = 0; row < DOME_ROWS; row++) {
            for (int column = 0; column < DOME_COLUMNS; column++) {
                domeVertex(builder, pose, row, column, zenith, zenithAlpha, horizon, horizonAlpha);
                domeVertex(builder, pose, row + 1, column, zenith, zenithAlpha, horizon, horizonAlpha);
                domeVertex(builder, pose, row + 1, column + 1, zenith, zenithAlpha, horizon, horizonAlpha);
                domeVertex(builder, pose, row, column + 1, zenith, zenithAlpha, horizon, horizonAlpha);
            }
        }
        RenderUtil.draw(builder);
    }

    private static void domeVertex(BufferBuilder builder, Matrix4f pose, int row, int column, float[] zenith,
                                   float zenithAlpha, float[] horizon, float horizonAlpha) {
        int index = (row * (DOME_COLUMNS + 1) + column) * 3;
        float up = DOME[index + 1];
        float t = Mth.clamp(up * 1.35F, 0.0F, 1.0F);
        builder.vertex(pose, DOME[index] * DOME_RADIUS, up * DOME_RADIUS, DOME[index + 2] * DOME_RADIUS)
                .color(Mth.lerp(t, horizon[0], zenith[0]), Mth.lerp(t, horizon[1], zenith[1]),
                        Mth.lerp(t, horizon[2], zenith[2]), Mth.lerp(t, horizonAlpha, zenithAlpha)).endVertex();
    }

    /** Uniform light over the whole sky. */
    private static void glowDome(Matrix4f pose, float r, float g, float b) {
        RenderUtil.screenBlend();
        BufferBuilder builder = RenderUtil.beginColored();
        for (int row = 0; row < DOME_ROWS; row++) {
            for (int column = 0; column < DOME_COLUMNS; column++) {
                glowVertex(builder, pose, row, column, r, g, b);
                glowVertex(builder, pose, row + 1, column, r, g, b);
                glowVertex(builder, pose, row + 1, column + 1, r, g, b);
                glowVertex(builder, pose, row, column + 1, r, g, b);
            }
        }
        RenderUtil.draw(builder);
    }

    private static void glowVertex(BufferBuilder builder, Matrix4f pose, int row, int column, float r, float g, float b) {
        int index = (row * (DOME_COLUMNS + 1) + column) * 3;
        float shade = 0.72F + 0.28F * DOME[index + 1];
        builder.vertex(pose, DOME[index] * DOME_RADIUS, DOME[index + 1] * DOME_RADIUS, DOME[index + 2] * DOME_RADIUS)
                .color(r * shade, g * shade, b * shade, 1.0F).endVertex();
    }

    /** Two drifting cloud layers on a flattened dome; their parallax hides the texture repeat. */
    private static void renderClouds(Matrix4f pose, float partialTick, float strength, float speed,
                                     float r, float g, float b) {
        float time = ClientEventState.time(partialTick) * speed;
        float angle = ClientEventState.windAngle(partialTick);
        float windX = Mth.cos(angle);
        float windZ = Mth.sin(angle);
        RenderUtil.screenBlend();
        int layers = RenderUtil.simplified() ? 1 : 2;
        for (int layer = 0; layer < layers; layer++) {
            float scale = layer == 0 ? 0.16F : 0.29F;
            float scroll = time * (layer == 0 ? 0.00055F : 0.0011F);
            // Texture coordinates may grow for hours; dropping whole repeats keeps them precise.
            float offsetU = Mth.frac(-windX * scroll + layer * 0.37F);
            float offsetV = Mth.frac(-windZ * scroll + layer * 0.61F);
            float light = strength * (layer == 0 ? 1.0F : 0.6F);
            BufferBuilder builder = RenderUtil.beginTextured(CLOUDS);
            for (int row = DOME_ROWS / 2; row < DOME_ROWS; row++) {
                for (int column = 0; column < DOME_COLUMNS; column++) {
                    cloudVertex(builder, pose, row, column, scale, offsetU, offsetV, r * light, g * light, b * light);
                    cloudVertex(builder, pose, row + 1, column, scale, offsetU, offsetV, r * light, g * light, b * light);
                    cloudVertex(builder, pose, row + 1, column + 1, scale, offsetU, offsetV, r * light, g * light, b * light);
                    cloudVertex(builder, pose, row, column + 1, scale, offsetU, offsetV, r * light, g * light, b * light);
                }
            }
            RenderUtil.draw(builder);
        }
    }

    private static void cloudVertex(BufferBuilder builder, Matrix4f pose, int row, int column, float scale,
                                    float offsetU, float offsetV, float r, float g, float b) {
        int index = (row * (DOME_COLUMNS + 1) + column) * 3;
        float x = DOME[index];
        float y = DOME[index + 1];
        float z = DOME[index + 2];
        float projection = scale / (y + 0.16F);
        float fade = Mth.clamp((y - 0.02F) * 3.2F, 0.0F, 1.0F);
        builder.vertex(pose, x * DOME_RADIUS, y * DOME_RADIUS, z * DOME_RADIUS)
                .uv(x * projection + offsetU, z * projection + offsetV)
                .color(r * fade, g * fade, b * fade, 1.0F).endVertex();
    }

    // ---- storm -----------------------------------------------------------------------------------------------------

    private static final float[] STORM_ZENITH = new float[3];

    private static void renderStorm(Matrix4f pose, float partialTick, float strength, Camera camera) {
        float time = ClientEventState.time(partialTick);
        // The sky slowly wanders between indigo and deep violet.
        float shift = 0.5F + 0.5F * Mth.sin(time * 0.009F);
        STORM_ZENITH[0] = Mth.lerp(shift, 0.030F, 0.075F);
        STORM_ZENITH[1] = Mth.lerp(shift, 0.012F, 0.014F);
        STORM_ZENITH[2] = Mth.lerp(shift, 0.090F, 0.115F);
        dome(pose, STORM_ZENITH, strength * 0.94F, strength);
        float flash = LightningRenderer.skyFlash(partialTick);
        renderClouds(pose, partialTick, strength * (0.55F + 0.9F * flash), 2.6F,
                Mth.lerp(shift, 0.34F, 0.50F), 0.16F, 0.62F);
        if (flash > 0.0F) {
            RenderUtil.screenBlend();
            BufferBuilder builder = RenderUtil.beginTextured(GLOW);
            LightningRenderer.addSkyGlow(builder, pose, camera.getPosition(), partialTick, strength);
            RenderUtil.draw(builder);
        }
    }

    // ---- aurora ----------------------------------------------------------------------------------------------------

    private static final float[] CURTAIN_HEIGHT = {0.0F, 0.10F, 0.42F, 1.0F};
    private static final float[] CURTAIN_LIGHT = {0.0F, 1.0F, 0.62F, 0.0F};
    /** Makes up for the average darkness of the ray texture. */
    private static final float AURORA_GAIN = 2.3F;

    /** Curtains of light hanging above the viewer, folded by travelling waves. */
    private static void renderAurora(Matrix4f pose, float partialTick, float strength) {
        ActiveEndEvent event = ClientEventState.event(EndEventType.END_AURORA);
        float time = ClientEventState.age(EndEventType.END_AURORA, partialTick);
        float heading = (event.seed() & 0xFFFF) / 65536.0F * Mth.TWO_PI;
        float alongX = Mth.cos(heading);
        float alongZ = Mth.sin(heading);
        boolean simplified = RenderUtil.simplified();
        int ribbons = simplified ? 3 : 6;
        int segments = simplified ? 28 : 72;

        glowDome(pose, 0.030F * strength, 0.012F * strength, 0.060F * strength);
        RenderUtil.screenBlend();
        BufferBuilder builder = RenderUtil.beginTextured(AURORA);
        for (int ribbon = 0; ribbon < ribbons; ribbon++) {
            float lane = (ribbon - (ribbons - 1) * 0.5F) * (simplified ? 56.0F : 30.0F);
            float offset = ribbon * 2.4F;
            float bottom = 46.0F + 9.0F * Mth.sin(offset * 1.7F);
            float light = strength * (0.62F + 0.38F * Mth.sin(time * 0.012F + offset * 2.1F));
            float previousX = 0.0F;
            float previousZ = 0.0F;
            float previousBase = 0.0F;
            float previousHeight = 0.0F;
            float previousU = 0.0F;
            float previousLight = 0.0F;
            float previousHue = 0.0F;
            for (int segment = 0; segment <= segments; segment++) {
                float t = segment / (float) segments;
                float along = (t - 0.5F) * 300.0F;
                float across = lane
                        + 15.0F * Mth.sin(t * 7.0F + time * 0.0065F + offset)
                        + 6.0F * Mth.sin(t * 17.0F - time * 0.0110F + offset * 1.9F)
                        + 2.0F * Mth.sin(t * 41.0F + time * 0.0210F + offset * 0.7F);
                float x = alongX * along - alongZ * across;
                float z = alongZ * along + alongX * across;
                float base = bottom + 5.0F * Mth.sin(t * 9.0F + time * 0.005F + offset);
                float height = 34.0F + 13.0F * Mth.sin(t * 6.0F - time * 0.008F + offset * 1.3F);
                float u = t * 5.0F + time * 0.0006F * (ribbon % 2 == 0 ? 1.0F : -1.0F) + offset;
                float glow = light * Mth.sin(t * Mth.PI)
                        * (0.6F + 0.4F * Mth.sin(t * 11.0F + time * 0.017F + offset * 3.0F));
                float hue = 0.5F + 0.5F * Mth.sin(t * 5.0F + time * 0.004F + offset * 1.1F);
                if (segment > 0) {
                    for (int row = 0; row < 3; row++) {
                        auroraVertex(builder, pose, previousX, previousBase, previousZ, previousHeight, row, previousU, previousLight, previousHue);
                        auroraVertex(builder, pose, previousX, previousBase, previousZ, previousHeight, row + 1, previousU, previousLight, previousHue);
                        auroraVertex(builder, pose, x, base, z, height, row + 1, u, glow, hue);
                        auroraVertex(builder, pose, x, base, z, height, row, u, glow, hue);
                    }
                }
                previousX = x;
                previousZ = z;
                previousBase = base;
                previousHeight = height;
                previousU = u;
                previousLight = glow;
                previousHue = hue;
            }
        }
        RenderUtil.draw(builder);
    }

    private static void auroraVertex(BufferBuilder builder, Matrix4f pose, float x, float base, float z, float height,
                                     int row, float u, float light, float hue) {
        float v = CURTAIN_HEIGHT[row];
        float shine = CURTAIN_LIGHT[row] * light * AURORA_GAIN;
        // Blue at the hem, violet in the body, pink towards the top; hue shifts the balance along the ribbon.
        float r = Mth.lerp(v, Mth.lerp(hue, 0.22F, 0.60F), 1.0F);
        float g = Mth.lerp(v, Mth.lerp(hue, 0.46F, 0.24F), 0.30F);
        float b = Mth.lerp(v, 1.0F, 0.80F);
        builder.vertex(pose, x, base + height * v, z).uv(u, 1.0F - v)
                .color(Math.min(1.0F, r * shine), Math.min(1.0F, g * shine), Math.min(1.0F, b * shine), 1.0F).endVertex();
    }

    // ---- supernova -------------------------------------------------------------------------------------------------

    /** Position of the star for a given event, equal on every client. The returned vector must not be modified. */
    public static Vector3f starDirection(long seed) {
        if (!starReady || starSeed != seed) {
            starReady = true;
            starSeed = seed;
            RandomSource random = RandomSource.create(seed);
            float azimuth = random.nextFloat() * Mth.TWO_PI;
            float elevation = 0.50F + random.nextFloat() * 0.25F;
            STAR_DIRECTION.set(Mth.cos(azimuth) * Mth.cos(elevation), Mth.sin(elevation),
                    Mth.sin(azimuth) * Mth.cos(elevation));
            for (int i = 0; i < SPARKS; i++) {
                SPARK_DATA[i * 4] = random.nextFloat() * Mth.TWO_PI;
                SPARK_DATA[i * 4 + 1] = 0.25F + random.nextFloat() * random.nextFloat() * 1.9F;
                SPARK_DATA[i * 4 + 2] = 0.5F + random.nextFloat() * 1.3F;
                SPARK_DATA[i * 4 + 3] = random.nextFloat();
            }
        }
        return STAR_DIRECTION;
    }

    private static void renderSupernovaBackdrop(Matrix4f pose, float partialTick, float strength) {
        float progress = ClientEventState.progress(EndEventType.SUPERNOVA, partialTick);
        float brightness = ClientConfig.SUPERNOVA_BRIGHTNESS.get().floatValue();
        float darkness = SupernovaTimeline.darkness(progress) * strength;
        if (darkness > 0.0F) {
            dome(pose, FogEffects.NOVA_DARK, darkness, darkness);
        }
        float glow = SupernovaTimeline.skyGlow(progress) * strength * brightness;
        if (glow > 0.0F) {
            float pulse = progress < SupernovaTimeline.BLAST
                    ? 0.85F + 0.15F * Mth.sin(ClientEventState.age(EndEventType.SUPERNOVA, partialTick) * 0.12F) : 1.0F;
            glow *= pulse;
            glowDome(pose, Math.min(0.9F, 0.34F * glow), Math.min(0.9F, 0.13F * glow), Math.min(0.9F, 0.50F * glow));
        }
    }

    private static void renderSupernova(Matrix4f pose, float partialTick, float strength) {
        ActiveEndEvent event = ClientEventState.event(EndEventType.SUPERNOVA);
        Vector3f direction = starDirection(event.seed());
        float progress = ClientEventState.progress(EndEventType.SUPERNOVA, partialTick);
        float age = ClientEventState.age(EndEventType.SUPERNOVA, partialTick);
        float sinceBlast = age - SupernovaTimeline.blastTick(event.duration());
        float light = SupernovaTimeline.starBrightness(progress) * strength
                * ClientConfig.SUPERNOVA_BRIGHTNESS.get().floatValue();
        float radius = SupernovaTimeline.starRadius(progress) * (1.0F + 0.02F * Mth.sin(age * 0.21F));

        RenderUtil.screenBlend();
        float nebula = SupernovaTimeline.nebula(progress) * strength
                * Math.min(1.5F, ClientConfig.SUPERNOVA_BRIGHTNESS.get().floatValue());
        if (nebula > 0.0F) {
            float size = 42.0F + 34.0F * SupernovaTimeline.section(progress, SupernovaTimeline.BLAST, 1.0F);
            BufferBuilder builder = RenderUtil.beginTextured(NEBULA);
            RenderUtil.skySprite(builder, pose, direction, 96.0F, size, age * 0.0006F,
                    0.85F * nebula, 0.60F * nebula, 0.95F * nebula);
            RenderUtil.skySprite(builder, pose, direction, 96.0F, size * 0.66F, 2.1F - age * 0.0009F,
                    0.55F * nebula, 0.35F * nebula, 0.75F * nebula);
            RenderUtil.draw(builder);
        }

        if (light > 0.0F) {
            BufferBuilder builder = RenderUtil.beginTextured(GLOW);
            RenderUtil.skySprite(builder, pose, direction, 95.0F, radius * 7.0F + 3.0F, 0.0F,
                    0.42F * light, 0.16F * light, 0.62F * light);
            RenderUtil.skySprite(builder, pose, direction, 95.0F, radius * 3.2F + 1.0F, 0.0F,
                    0.80F * light, 0.38F * light, 0.85F * light);
            RenderUtil.draw(builder);

            float rays = light * SupernovaTimeline.ramp(progress, SupernovaTimeline.FORMATION_START, 0.5F);
            if (rays > 0.0F) {
                builder = RenderUtil.beginTextured(RAYS);
                RenderUtil.skySprite(builder, pose, direction, 94.0F, radius * 4.6F, age * 0.0021F,
                        0.60F * rays, 0.34F * rays, 0.75F * rays);
                RenderUtil.skySprite(builder, pose, direction, 94.0F, radius * 3.4F, 1.0F - age * 0.0034F,
                        0.70F * rays, 0.36F * rays, 0.60F * rays);
                RenderUtil.draw(builder);
            }

            builder = RenderUtil.beginTextured(STAR);
            RenderUtil.skySprite(builder, pose, direction, 93.0F, radius * 1.25F, age * 0.0045F, light, 0.80F * light, light);
            RenderUtil.skySprite(builder, pose, direction, 93.0F, radius * 1.12F, 2.0F - age * 0.0070F,
                    0.9F * light, 0.7F * light, light);
            RenderUtil.draw(builder);
        }
        renderEnergyRings(pose, direction, progress, age, sinceBlast, strength);
        if (sinceBlast > 0.0F && sinceBlast < 420.0F) {
            renderSparks(pose, direction, sinceBlast, strength);
        }
    }

    /** Slow pulses rolling over the sky during the expansion, then three fast shock fronts. */
    private static void renderEnergyRings(Matrix4f pose, Vector3f direction, float progress, float age,
                                          float sinceBlast, float strength) {
        float pulses = SupernovaTimeline.ramp(progress, SupernovaTimeline.EXPANSION_START, 0.5F)
                * (sinceBlast < 0.0F ? 1.0F : 0.0F) * strength;
        if (pulses <= 0.0F && (sinceBlast < 0.0F || sinceBlast > 260.0F)) {
            return;
        }
        BufferBuilder builder = RenderUtil.beginTextured(RING);
        if (pulses > 0.0F) {
            for (int i = 0; i < 3; i++) {
                float t = Mth.frac(age / 150.0F + i / 3.0F);
                float light = pulses * 0.42F * Mth.sin(t * Mth.PI);
                RenderUtil.skySprite(builder, pose, direction, 92.0F, 12.0F + 125.0F * t, i * 2.0F,
                        0.75F * light, 0.35F * light, light);
            }
        }
        if (sinceBlast >= 0.0F) {
            for (int i = 0; i < 3; i++) {
                float t = (sinceBlast - i * 16.0F) / (110.0F + i * 50.0F);
                if (t > 0.0F && t < 1.0F) {
                    float light = strength * (1.0F - t) * (1.0F - i * 0.22F);
                    RenderUtil.skySprite(builder, pose, direction, 92.0F, 6.0F + 230.0F * Mth.sqrt(t) * (1.0F - i * 0.2F),
                            i * 1.3F, light, (0.72F - i * 0.2F) * light, light);
                }
            }
        }
        RenderUtil.draw(builder);
    }

    /** Embers of the star streaming out across the sky. */
    private static void renderSparks(Matrix4f pose, Vector3f direction, float sinceBlast, float strength) {
        int amount = Math.min(SPARKS, (int) (SPARKS * ParticleSpawner.density()));
        if (amount == 0) {
            return;
        }
        float horizontal = Mth.sqrt(direction.x * direction.x + direction.z * direction.z);
        float rightX = -direction.z / horizontal;
        float rightZ = direction.x / horizontal;
        float upX = -rightZ * direction.y;
        float upZ = rightX * direction.y;
        float spread = 1.0F - (float) Math.exp(-sinceBlast / 95.0F);
        float fade = strength * Mth.clamp((420.0F - sinceBlast) / 260.0F, 0.0F, 1.0F);
        BufferBuilder builder = RenderUtil.beginTextured(GLOW);
        for (int i = 0; i < amount; i++) {
            float angle = SPARK_DATA[i * 4];
            float distance = SPARK_DATA[i * 4 + 1] * spread;
            float cos = Mth.cos(angle) * distance;
            float sin = Mth.sin(angle) * distance;
            SCRATCH.set(direction.x + rightX * cos + upX * sin, direction.y + horizontal * sin,
                    direction.z + rightZ * cos + upZ * sin).normalize();
            float hue = SPARK_DATA[i * 4 + 3];
            float twinkle = fade * (0.7F + 0.3F * Mth.sin(sinceBlast * 0.3F + angle * 9.0F));
            RenderUtil.skySprite(builder, pose, SCRATCH, 91.0F, SPARK_DATA[i * 4 + 2] * (1.3F - 0.5F * spread), 0.0F,
                    twinkle, (0.45F + 0.3F * hue) * twinkle, (0.8F + 0.2F * hue) * twinkle);
        }
        RenderUtil.draw(builder);
    }
}
