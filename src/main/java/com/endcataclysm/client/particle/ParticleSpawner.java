package com.endcataclysm.client.particle;

import com.endcataclysm.client.ClientEventState;
import com.endcataclysm.client.render.SkyEffects;
import com.endcataclysm.config.ClientConfig;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.SupernovaTimeline;
import com.endcataclysm.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Decides how many particles appear where. Runs once per client tick, only while an event is visible. */
public final class ParticleSpawner {
    private static final RandomSource RANDOM = RandomSource.create();
    private static final int NO_GROUND = Integer.MIN_VALUE;

    private ParticleSpawner() {
    }

    /** Combined particle multiplier: this mod's density, its low-particle mode and the vanilla option. */
    public static float density() {
        float density = ClientConfig.PARTICLE_DENSITY.get().floatValue();
        if (ClientConfig.LOW_PARTICLE_MODE.get()) {
            density *= 0.25F;
        }
        return density * switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0F;
            case DECREASED -> 0.5F;
            case MINIMAL -> 0.2F;
        };
    }

    public static void tick(Minecraft minecraft, ClientLevel level) {
        float density = density();
        if (density <= 0.0F) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        fog(level, camera, density * strength(EndEventType.END_FOG));
        rain(level, camera, density * strength(EndEventType.END_RAIN));
        wind(level, camera, density * strength(EndEventType.END_WIND), 1.0F);
        aurora(level, camera, density * strength(EndEventType.END_AURORA));
        storm(level, camera, density * strength(EndEventType.END_STORM));
        quake(level, camera, density * strength(EndEventType.END_QUAKE));
        supernova(level, camera, density * strength(EndEventType.SUPERNOVA));
    }

    private static float strength(EndEventType type) {
        return ClientEventState.intensity(type, 1.0F);
    }

    private static void fog(ClientLevel level, Vec3 camera, float amount) {
        for (int i = count(amount * 1.6F); i > 0; i--) {
            spawnInAir(level, ModParticles.END_MIST.get(), camera, 26.0, 9.0,
                    spread(0.018), spread(0.004), spread(0.018));
        }
        for (int i = count(amount * 0.7F); i > 0; i--) {
            spawnInAir(level, ModParticles.ENERGY_MOTE.get(), camera, 18.0, 7.0,
                    spread(0.012), 0.004, spread(0.012));
        }
    }

    private static void rain(ClientLevel level, Vec3 camera, float amount) {
        for (int i = count(amount * 26.0F); i > 0; i--) {
            // Square root of a uniform value would be even; squaring towards the centre favours the visible area.
            double angle = RANDOM.nextDouble() * Mth.TWO_PI;
            double radius = 1.5 + 24.0 * Math.pow(RANDOM.nextDouble(), 0.7);
            double x = camera.x + Math.cos(angle) * radius;
            double z = camera.z + Math.sin(angle) * radius;
            double y = camera.y + 9.0 + RANDOM.nextDouble() * 9.0;
            if (isOpen(level, x, y, z)) {
                level.addParticle(ModParticles.ENERGY_RAIN.get(), x, y, z,
                        0.05, -0.62 - RANDOM.nextDouble() * 0.25, 0.03);
            }
        }
    }

    private static void wind(ClientLevel level, Vec3 camera, float amount, float speed) {
        if (amount <= 0.0F) {
            return;
        }
        float time = ClientEventState.time(0.0F);
        float gust = 0.7F + 0.3F * Mth.sin(time * 0.031F) * Mth.sin(time * 0.017F + 0.8F);
        float angle = ClientEventState.windAngle(0.0F);
        double dx = Mth.cos(angle);
        double dz = Mth.sin(angle);
        for (int i = count(amount * 5.5F * gust); i > 0; i--) {
            double velocity = (0.75 + RANDOM.nextDouble() * 0.5) * gust * speed;
            // Start upwind so that the streaks pass the viewer in the middle of their life.
            double back = 6.0 + RANDOM.nextDouble() * 22.0;
            double side = (RANDOM.nextDouble() - 0.5) * 46.0;
            double x = camera.x - dx * back - dz * side;
            double z = camera.z - dz * back + dx * side;
            double y = camera.y + (RANDOM.nextDouble() - 0.35) * 18.0;
            if (isOpen(level, x, y, z)) {
                level.addParticle(ModParticles.WIND_STREAK.get(), x, y, z, dx * velocity, 0.0, dz * velocity);
            }
        }
    }

    private static void aurora(ClientLevel level, Vec3 camera, float amount) {
        for (int i = count(amount * 0.8F); i > 0; i--) {
            spawnInAir(level, ModParticles.ENERGY_MOTE.get(), camera, 24.0, 12.0,
                    spread(0.01), -0.012, spread(0.01));
        }
    }

    private static void storm(ClientLevel level, Vec3 camera, float amount) {
        wind(level, camera, amount * 1.5F, 1.45F);
        for (int i = count(amount * 0.5F); i > 0; i--) {
            float angle = ClientEventState.windAngle(0.0F);
            spawnInAir(level, ModParticles.END_MIST.get(), camera, 30.0, 10.0,
                    Mth.cos(angle) * 0.12, 0.0, Mth.sin(angle) * 0.12);
        }
        // Energy gathers where islands end: sample a few columns and light up those bordering on the void.
        for (int i = count(amount * 9.0F); i > 0; i--) {
            double x = camera.x + spread(44.0);
            double z = camera.z + spread(44.0);
            int ground = ground(level, x, z);
            if (ground == NO_GROUND) {
                continue;
            }
            boolean edge = isEdge(level, x, z, ground);
            if (edge || RANDOM.nextInt(9) == 0) {
                double y = edge ? ground - RANDOM.nextDouble() * 3.0 + 0.6 : ground + 0.3;
                level.addParticle(ModParticles.ENERGY_MOTE.get(), x, y, z, spread(0.03), 0.05, spread(0.03));
                if (RANDOM.nextInt(4) == 0) {
                    level.addParticle(ModParticles.ENERGY_ARC.get(), x, ground + 0.7, z, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    private static void quake(ClientLevel level, Vec3 camera, float amount) {
        ActiveEndEvent event = ClientEventState.event(EndEventType.END_QUAKE);
        if (event == null || amount <= 0.0F) {
            return;
        }
        float power = event.quakeSeverity().particles();
        for (int i = count(amount * 16.0F * power); i > 0; i--) {
            double x = camera.x + spread(26.0);
            double z = camera.z + spread(26.0);
            int ground = ground(level, x, z);
            if (ground != NO_GROUND) {
                level.addParticle(ModParticles.QUAKE_EMBER.get(), x, ground + 0.05, z, spread(0.05),
                        0.10 + RANDOM.nextDouble() * 0.28 * power, spread(0.05));
            }
        }
        // Occasional small fountain from one spot, as if pressure escaped.
        if (RANDOM.nextFloat() < amount * 0.12F * power) {
            double x = camera.x + spread(20.0);
            double z = camera.z + spread(20.0);
            int ground = ground(level, x, z);
            if (ground != NO_GROUND) {
                for (int i = 0; i < 10; i++) {
                    level.addParticle(ModParticles.QUAKE_EMBER.get(), x + spread(0.3), ground + 0.05, z + spread(0.3),
                            spread(0.06), 0.25 + RANDOM.nextDouble() * 0.35, spread(0.06));
                }
                level.addParticle(ModParticles.ENERGY_ARC.get(), x, ground + 0.4, z, 0.0, 0.0, 0.0);
            }
        }
    }

    private static void supernova(ClientLevel level, Vec3 camera, float amount) {
        ActiveEndEvent event = ClientEventState.event(EndEventType.SUPERNOVA);
        if (event == null || amount <= 0.0F) {
            return;
        }
        float progress = ClientEventState.progress(EndEventType.SUPERNOVA, 1.0F);
        Vector3f star = SkyEffects.starDirection(event.seed());
        switch (SupernovaTimeline.phase(progress)) {
            case PREPARATION -> { }
            case FORMATION -> drift(level, camera, amount
                    * SupernovaTimeline.ramp(progress, SupernovaTimeline.FORMATION_START,
                    SupernovaTimeline.EXPANSION_START), star, 0.03);
            // Everything is drawn towards the star before it bursts.
            case EXPANSION -> drift(level, camera, amount * 3.5F, star, 0.09);
            case SUPERNOVA -> drift(level, camera, amount * 7.0F, star, -0.35);
            case AFTERMATH -> {
                float rest = 1.0F - SupernovaTimeline.ramp(progress, 0.85F, 1.0F);
                drift(level, camera, amount * 2.5F * rest, star, -0.02);
                for (int i = count(amount * 2.0F * rest); i > 0; i--) {
                    spawnInAir(level, ModParticles.ENERGY_MOTE.get(), camera, 22.0, 10.0,
                            spread(0.015), -0.01, spread(0.015));
                }
            }
        }
        if (ClientEventState.passed(EndEventType.SUPERNOVA, SupernovaTimeline.blastTick(event.duration()))) {
            burst(level, camera, (int) (amount * 260.0F), star);
        }
    }

    private static void drift(ClientLevel level, Vec3 camera, float amount, Vector3f star, double speed) {
        for (int i = count(amount); i > 0; i--) {
            spawnInAir(level, RANDOM.nextInt(3) == 0 ? ModParticles.ENERGY_MOTE.get() : ModParticles.STAR_DUST.get(),
                    camera, 24.0, 12.0, star.x * speed + spread(0.02), star.y * speed + spread(0.02),
                    star.z * speed + spread(0.02));
        }
    }

    /** The shock front sweeping past the viewer. */
    private static void burst(ClientLevel level, Vec3 camera, int amount, Vector3f star) {
        for (int i = 0; i < amount; i++) {
            double speed = 0.5 + RANDOM.nextDouble() * 1.1;
            spawnInAir(level, ModParticles.STAR_DUST.get(),
                    camera.add(star.x * 20.0, star.y * 14.0, star.z * 20.0), 26.0, 14.0,
                    -star.x * speed + spread(0.3), -star.y * speed * 0.4 + spread(0.2), -star.z * speed + spread(0.3));
        }
    }

    private static void spawnInAir(ClientLevel level, SimpleParticleType type, Vec3 center, double horizontal,
                                   double vertical, double vx, double vy, double vz) {
        double x = center.x + spread(horizontal);
        double y = center.y + spread(vertical);
        double z = center.z + spread(horizontal);
        if (isOpen(level, x, y, z)) {
            level.addParticle(type, x, y, z, vx, vy, vz);
        }
    }

    /** Keeps weather out of buildings and caves with a single height map lookup. */
    private static boolean isOpen(ClientLevel level, double x, double y, double z) {
        return y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    private static int ground(ClientLevel level, double x, double z) {
        int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return height <= level.getMinBuildHeight() ? NO_GROUND : height;
    }

    private static boolean isEdge(ClientLevel level, double x, double z, int ground) {
        return ground(level, x + 2, z) < ground - 8 || ground(level, x - 2, z) < ground - 8
                || ground(level, x, z + 2) < ground - 8 || ground(level, x, z - 2) < ground - 8;
    }

    /** Integer count whose average is the given amount. */
    private static int count(float amount) {
        int whole = (int) amount;
        return RANDOM.nextFloat() < amount - whole ? whole + 1 : whole;
    }

    private static double spread(double range) {
        return (RANDOM.nextDouble() * 2.0 - 1.0) * range;
    }
}
