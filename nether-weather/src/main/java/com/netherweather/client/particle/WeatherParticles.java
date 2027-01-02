package com.netherweather.client.particle;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.netherweather.client.ClientWeather;
import com.netherweather.client.StormEvents;
import com.netherweather.client.ZoneLook;
import com.netherweather.config.ClientConfig;
import com.netherweather.config.GraphicsPreset;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Particle system for thousands of weather particles. All state lives in flat arrays and everything is drawn in a single
 * call, which avoids one object, one bounding box and one collision test per particle as in the vanilla engine.
 */
public final class WeatherParticles {
    private static final int MAX = 20000 + 128;
    private static final float CLOUD_RADIUS = 52.0F;
    private static final float TILE = 0.25F;

    private final float[] x = new float[MAX];
    private final float[] y = new float[MAX];
    private final float[] z = new float[MAX];
    private final float[] ox = new float[MAX];
    private final float[] oy = new float[MAX];
    private final float[] oz = new float[MAX];
    private final float[] vx = new float[MAX];
    private final float[] vy = new float[MAX];
    private final float[] vz = new float[MAX];
    private final float[] size = new float[MAX];
    private final float[] phase = new float[MAX];
    private final float[] light = new float[MAX];
    private final float[] hue = new float[MAX];
    private final short[] age = new short[MAX];
    private final short[] life = new short[MAX];
    private final byte[] kinds = new byte[MAX];
    private final byte[] zones = new byte[MAX];
    private final byte[] tiles = new byte[MAX];
    private int count;
    private int clouds;
    /** Positions are stored relative to this block to keep float precision far away from the origin. */
    private int baseX;
    private int baseZ;

    private final RandomSource random = RandomSource.create();
    private final BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();

    public void clear() {
        count = 0;
        clouds = 0;
    }

    public int count() {
        return count;
    }

    // ---- simulation ------------------------------------------------------------------------------------------------

    public void tick(Minecraft minecraft, ClientLevel level, ClientWeather weather, Vec3 camera) {
        rebase(camera);
        GraphicsPreset preset = ClientConfig.PRESET.get();
        float reach = Math.min(preset.radius(), minecraft.options.getEffectiveRenderDistance() * 12.0F);
        move(level, weather, camera, reach);
        spawn(minecraft, level, weather, camera, preset, reach);
    }

    private void rebase(Vec3 camera) {
        int newX = Mth.floor(camera.x) & ~255;
        int newZ = Mth.floor(camera.z) & ~255;
        if (newX != baseX || newZ != baseZ) {
            float shiftX = baseX - newX;
            float shiftZ = baseZ - newZ;
            for (int i = 0; i < count; i++) {
                x[i] += shiftX;
                ox[i] += shiftX;
                z[i] += shiftZ;
                oz[i] += shiftZ;
            }
            baseX = newX;
            baseZ = newZ;
        }
    }

    private void move(ClientLevel level, ClientWeather weather, Vec3 camera, float reach) {
        double time = weather.time(0.0F);
        float t = (float) (time % 72000.0);
        float cx = (float) (camera.x - baseX);
        float cy = (float) camera.y;
        float cz = (float) (camera.z - baseZ);
        StormEvents.Vortex vortex = weather.events().vortices().isEmpty() ? null : weather.events().vortices().get(0);
        float vortexPower = vortex == null ? 0.0F : vortex.power(time);
        float vortexX = vortex == null ? 0.0F : (float) (vortex.x(time) - baseX);
        float vortexZ = vortex == null ? 0.0F : (float) (vortex.z(time) - baseZ);

        for (int i = 0; i < count; i++) {
            ParticleKind kind = ParticleKind.VALUES[kinds[i]];
            boolean cloud = kind == ParticleKind.CLOUD;
            float limit = cloud ? CLOUD_RADIUS + 14.0F : reach + 6.0F;
            float dx = x[i] - cx;
            float dz = z[i] - cz;
            if (++age[i] >= life[i] || dx * dx + dz * dz > limit * limit || Math.abs(y[i] - cy) > limit) {
                remove(i--);
                continue;
            }
            ox[i] = x[i];
            oy[i] = y[i];
            oz[i] = z[i];

            int zone = zones[i];
            // Three crossed waves in space and time: neighbours drift alike, but no path is straight.
            float swirl = kind.turbulence * (0.016F + 0.050F * weather.intensity(zone));
            float p = phase[i];
            float tx = Mth.sin(y[i] * 0.31F + t * 0.047F + p) + 0.6F * Mth.sin(z[i] * 0.43F - t * 0.071F);
            float ty = Mth.sin(x[i] * 0.27F + t * 0.053F + p * 1.3F) + 0.5F * Mth.sin(z[i] * 0.37F + t * 0.083F);
            float tz = Mth.sin(y[i] * 0.29F - t * 0.043F + p * 0.7F) + 0.6F * Mth.sin(x[i] * 0.41F + t * 0.067F);
            float goalX = weather.windX(zone) * kind.wind + tx * swirl;
            float goalY = -kind.fall + ty * swirl * 0.6F;
            float goalZ = weather.windZ(zone) * kind.wind + tz * swirl;

            if (vortexPower > 0.0F && !cloud) {
                float rx = x[i] - vortexX;
                float rz = z[i] - vortexZ;
                float r = Mth.sqrt(rx * rx + rz * rz) + 0.01F;
                if (r < 24.0F) {
                    float grip = vortexPower * Mth.clamp((24.0F - r) / 12.0F, 0.0F, 1.0F);
                    float spin = (vortex.clockwise() ? 0.55F : -0.55F) * grip / r;
                    // Around the axis, slightly inwards outside the wall and outwards inside of it, and up.
                    float pull = (r > 8.0F ? -0.10F : 0.12F) * grip / r;
                    goalX = Mth.lerp(grip, goalX, -rz * spin + rx * pull);
                    goalZ = Mth.lerp(grip, goalZ, rx * spin + rz * pull);
                    goalY += 0.16F * grip;
                }
            }
            // Heavier (larger) particles answer more slowly to a change of wind.
            float response = cloud ? 0.04F : 0.13F / (1.0F + size[i] * 4.0F);
            vx[i] += (goalX - vx[i]) * response;
            vy[i] += (goalY - vy[i]) * response;
            vz[i] += (goalZ - vz[i]) * response;
            x[i] += vx[i];
            y[i] += vy[i];
            z[i] += vz[i];

            // A block lookup every fourth tick is enough to stop particles at walls and the ground.
            if (!cloud && (i + age[i] & 3) == 0 && life[i] - age[i] > 6 && isSolid(level, x[i], y[i], z[i])) {
                life[i] = (short) (age[i] + 6);
                vx[i] = vy[i] = vz[i] = 0.0F;
            }
        }
    }

    private boolean isSolid(ClientLevel level, float px, float py, float pz) {
        position.set(Mth.floor(px) + baseX, Mth.floor(py), Mth.floor(pz) + baseZ);
        return level.getBlockState(position).canOcclude();
    }

    private void remove(int i) {
        if (kinds[i] == ParticleKind.CLOUD.ordinal()) {
            clouds--;
        }
        int last = --count;
        x[i] = x[last];
        y[i] = y[last];
        z[i] = z[last];
        ox[i] = ox[last];
        oy[i] = oy[last];
        oz[i] = oz[last];
        vx[i] = vx[last];
        vy[i] = vy[last];
        vz[i] = vz[last];
        size[i] = size[last];
        phase[i] = phase[last];
        light[i] = light[last];
        hue[i] = hue[last];
        age[i] = age[last];
        life[i] = life[last];
        kinds[i] = kinds[last];
        zones[i] = zones[last];
        tiles[i] = tiles[last];
    }

    /**
     * Tries a constant number of positions per tick and accepts each according to the weather at that very place. Hence
     * the amount follows the weather smoothly, and a storm across a biome border is populated over there, not here.
     */
    private void spawn(Minecraft minecraft, ClientLevel level, ClientWeather weather, Vec3 camera,
                       GraphicsPreset preset, float reach) {
        float option = switch (minecraft.options.particles().get()) {
            case ALL -> 1.0F;
            case DECREASED -> 0.5F;
            case MINIMAL -> 0.2F;
        };
        int configured = ClientConfig.PARTICLE_LIMIT.get();
        int limit = (int) ((configured > 0 ? configured : preset.particles()) * option);
        float shelter = weather.shelter(1.0F);
        // About 100 ticks of life on average; most attempts fail in calm weather or inside blocks.
        int attempts = Math.min(limit / 45, limit - (count - clouds));
        for (int n = 0; n < attempts; n++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            float distance = reach * (float) Math.pow(random.nextFloat(), 0.8);
            double px = camera.x + Mth.cos(angle) * distance;
            double pz = camera.z + Mth.sin(angle) * distance;
            double py = camera.y + (random.nextFloat() - 0.45F) * reach * 0.95F;
            int zone = weather.map().zoneAt(px, pz);
            if (zone < 0) {
                continue;
            }
            float intensity = weather.intensity(zone);
            float storm = ClientWeather.storminess(intensity);
            float amount = 0.13F * Math.min(1.0F, intensity / 0.3F) + 0.62F * storm;
            amount *= 1.0F + 0.45F * weather.gust(zone);
            if (random.nextFloat() >= amount || distance < 14.0F && random.nextFloat() < shelter
                    || !isAir(level, px, py, pz)) {
                continue;
            }
            add(ParticleMix.of(zone).pick(storm, random.nextFloat()), zone, px, py, pz, weather);
        }

        int cloudLimit = (int) (preset.clouds() * Math.max(0.4F, option));
        for (int n = 0; n < 2 && clouds < cloudLimit; n++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            float distance = 7.0F + (CLOUD_RADIUS - 7.0F) * random.nextFloat();
            double px = camera.x + Mth.cos(angle) * distance;
            double pz = camera.z + Mth.sin(angle) * distance;
            double py = camera.y + (random.nextFloat() - 0.4F) * 26.0F;
            int zone = weather.map().zoneAt(px, pz);
            if (zone >= 0 && random.nextFloat() < ClientWeather.storminess(weather.intensity(zone)) * (1.0F - shelter)
                    && isAir(level, px, py, pz)) {
                add(ParticleKind.CLOUD, zone, px, py, pz, weather);
            }
        }
    }

    private boolean isAir(ClientLevel level, double px, double py, double pz) {
        BlockState state = level.getBlockState(position.set(px, py, pz));
        return state.isAir() && !level.isOutsideBuildHeight(position);
    }

    private void add(ParticleKind kind, int zone, double px, double py, double pz, ClientWeather weather) {
        if (count >= MAX) {
            return;
        }
        int i = count++;
        x[i] = ox[i] = (float) (px - baseX);
        y[i] = oy[i] = (float) py;
        z[i] = oz[i] = (float) (pz - baseZ);
        vx[i] = weather.windX(zone) * kind.wind;
        vy[i] = -kind.fall;
        vz[i] = weather.windZ(zone) * kind.wind;
        // Many small ones, few large ones.
        float roll = random.nextFloat();
        size[i] = Mth.lerp(roll * roll, kind.minSize, kind.maxSize);
        phase[i] = random.nextFloat() * Mth.TWO_PI;
        light[i] = 0.55F + 0.45F * random.nextFloat();
        hue[i] = random.nextFloat();
        age[i] = 0;
        life[i] = (short) Mth.nextInt(random, kind.minLife, kind.maxLife);
        kinds[i] = (byte) kind.ordinal();
        zones[i] = (byte) zone;
        tiles[i] = (byte) kind.tiles[random.nextInt(kind.tiles.length)];
        if (kind == ParticleKind.CLOUD) {
            clouds++;
        }
    }

    // ---- drawing ---------------------------------------------------------------------------------------------------

    /**
     * Writes all quads. Colours are premultiplied: RGB is the light that is added, alpha how much of the background is
     * covered. Glowing sparks and dark ash can thus share one draw call.
     */
    public void addTo(BufferBuilder builder, Matrix4f pose, Camera camera, ClientWeather weather, float partialTick,
                      float reach, Matrix4f projection) {
        // How far the corners of the picture are from its middle, one block away from the viewer.
        float wide = (float) Math.sqrt(1.0 / (projection.m00() * projection.m00()) + 1.0 / (projection.m11() * projection.m11())) * 1.05F;
        float slant = Mth.sqrt(1.0F + wide * wide);
        Vec3 origin = camera.getPosition();
        float cx = (float) (origin.x - baseX);
        float cy = (float) origin.y;
        float cz = (float) (origin.z - baseZ);
        Vector3f forward = camera.getLookVector();
        Vector3f up = camera.getUpVector();
        Vector3f left = camera.getLeftVector();
        float flash = weather.flashAtCamera(origin, partialTick);

        // Clouds first, so that sparks and spores stay visible in front of them.
        for (int pass = clouds > 0 ? 0 : 1; pass < 2; pass++) {
            for (int i = 0; i < count; i++) {
                ParticleKind kind = ParticleKind.VALUES[kinds[i]];
                boolean cloud = kind == ParticleKind.CLOUD;
                if (cloud != (pass == 0)) {
                    continue;
                }
                float px = Mth.lerp(partialTick, ox[i], x[i]) - cx;
                float py = Mth.lerp(partialTick, oy[i], y[i]) - cy;
                float pz = Mth.lerp(partialTick, oz[i], z[i]) - cz;
                float s = size[i];
                float depth = px * forward.x() + py * forward.y() + pz * forward.z();
                float square = px * px + py * py + pz * pz;
                // Most of them are beside or behind the viewer. The quad reaches at most this far from its middle.
                float half = s * (kind.stretch > 0.0F ? 2.0F + kind.stretch * 4.0F * (Math.abs(vx[i]) + Math.abs(vy[i]) + Math.abs(vz[i])) : 1.5F) + 0.3F;
                float border = depth * wide + half * slant;
                if (depth < -half || border < 0.0F || square - depth * depth > border * border) {
                    continue;
                }
                float distance = Mth.sqrt(square);
                if (!cloud) {
                    // Below about two pixels a sprite would flicker in and out between pixel centres.
                    s = Math.max(s, distance * 0.0042F);
                }
                float time = age[i] + partialTick;
                float fade = fade(kind, time, life[i], distance, cloud ? CLOUD_RADIUS + 8.0F : reach, cloud);
                if (fade < 0.01F) {
                    continue;
                }
                float shine = light[i] * fade;
                if (kind.flicker > 0.0F) {
                    float wave = Mth.sin(time * 0.37F + phase[i]) * Mth.sin(time * 0.83F + phase[i] * 2.7F);
                    shine *= 1.0F - kind.flicker * (0.5F + 0.5F * wave);
                }
                color(kind, i, weather, shine, fade, flash);

                float ax;
                float ay;
                float az;
                float bx;
                float by;
                float bz;
                if (kind.stretch > 0.0F) {
                    // Along the flight path, turned towards the viewer around it.
                    float speed = Mth.sqrt(vx[i] * vx[i] + vy[i] * vy[i] + vz[i] * vz[i]) + 1.0E-4F;
                    float reachOut = s * (1.0F + kind.stretch * speed * 4.0F) / speed;
                    bx = vx[i] * reachOut;
                    by = vy[i] * reachOut;
                    bz = vz[i] * reachOut;
                    ax = by * pz - bz * py;
                    ay = bz * px - bx * pz;
                    az = bx * py - by * px;
                    float scale = s / (Mth.sqrt(ax * ax + ay * ay + az * az) + 1.0E-4F);
                    ax *= scale;
                    ay *= scale;
                    az *= scale;
                } else {
                    float angle = phase[i] + time * kind.spin * (hue[i] - 0.5F) * 2.0F;
                    float cos = Mth.cos(angle) * s;
                    float sin = Mth.sin(angle) * s;
                    // Narrowing one axis reads as a flake tumbling in space.
                    float edge = 1.0F - kind.tumble * (0.5F + 0.5F * Mth.sin(phase[i] * 3.0F + time * 0.16F)) * 0.85F;
                    ax = (left.x() * cos + up.x() * sin) * edge;
                    ay = (left.y() * cos + up.y() * sin) * edge;
                    az = (left.z() * cos + up.z() * sin) * edge;
                    bx = up.x() * cos - left.x() * sin;
                    by = up.y() * cos - left.y() * sin;
                    bz = up.z() * cos - left.z() * sin;
                }
                float u = (tiles[i] & 3) * TILE;
                float v = (tiles[i] >> 2) * TILE;
                vertex(builder, pose, px - ax - bx, py - ay - by, pz - az - bz, u, v + TILE);
                vertex(builder, pose, px - ax + bx, py - ay + by, pz - az + bz, u, v);
                vertex(builder, pose, px + ax + bx, py + ay + by, pz + az + bz, u + TILE, v);
                vertex(builder, pose, px + ax - bx, py + ay - by, pz + az - bz, u + TILE, v + TILE);
            }
        }
    }

    private static float fade(ParticleKind kind, float time, int life, float distance, float reach, boolean cloud) {
        float in = cloud ? 45.0F : Math.min(14.0F, kind.minLife * 0.3F);
        float out = cloud ? 55.0F : Math.min(18.0F, kind.minLife * 0.4F);
        float fade = Mth.clamp(time / in, 0.0F, 1.0F) * Mth.clamp((life - time) / out, 0.0F, 1.0F);
        fade *= Mth.clamp((reach - distance) / (reach * 0.35F), 0.0F, 1.0F);
        // Never let something fill the lens.
        return fade * (cloud ? Mth.clamp((distance - 3.0F) / 9.0F, 0.0F, 1.0F) : Mth.clamp(distance / 0.9F - 0.25F, 0.0F, 1.0F));
    }

    private float red;
    private float green;
    private float blue;
    private float alpha;

    private void color(ParticleKind kind, int i, ClientWeather weather, float shine, float fade, float flash) {
        if (kind == ParticleKind.CLOUD || kind == ParticleKind.STREAK) {
            ZoneLook look = ZoneLook.of(zones[i]);
            boolean cloud = kind == ParticleKind.CLOUD;
            float strength = cloud ? 0.34F * fade : 0.30F * shine;
            float tone = cloud ? 0.75F + 0.55F * light[i] : 0.9F;
            float glow = flash * 0.7F;
            red = (look.stormFog[0] * tone + look.flash[0] * glow + (cloud ? 0.0F : 0.25F)) * strength;
            green = (look.stormFog[1] * tone + look.flash[1] * glow + (cloud ? 0.0F : 0.25F)) * strength;
            blue = (look.stormFog[2] * tone + look.flash[2] * glow + (cloud ? 0.0F : 0.25F)) * strength;
            alpha = strength * kind.opacity;
        } else {
            float h = hue[i];
            float boost = 1.0F + flash * 0.8F;
            red = Mth.lerp(h, kind.color[0], kind.accent[0]) * shine * boost;
            green = Mth.lerp(h, kind.color[1], kind.accent[1]) * shine * boost;
            blue = Mth.lerp(h, kind.color[2], kind.accent[2]) * shine * boost;
            alpha = fade * kind.opacity;
        }
        // Stored as bytes: values above 1 would wrap around.
        red = Math.min(1.0F, red);
        green = Math.min(1.0F, green);
        blue = Math.min(1.0F, blue);
        alpha = Math.min(1.0F, alpha);
    }

    private void vertex(BufferBuilder builder, Matrix4f pose, float px, float py, float pz, float u, float v) {
        builder.vertex(pose, px, py, pz).uv(u, v).color(red, green, blue, alpha).endVertex();
    }
}
