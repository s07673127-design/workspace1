package com.netherweather.client;

import com.netherweather.client.particle.WeatherParticles;
import com.netherweather.client.sound.WeatherSounds;
import com.netherweather.config.ClientConfig;
import com.netherweather.network.WeatherPacket;
import com.netherweather.weather.WeatherZone;
import com.netherweather.weather.WeatherZones;
import com.netherweather.weather.WindModel;
import com.netherweather.weather.ZoneWeather;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Everything the renderers, particles and sounds need to know about the weather, updated once per client tick. */
public final class ClientWeather {
    private static final int ZONES = WeatherZone.COUNT;
    // After ZONES, which sizes its arrays.
    private static final ClientWeather INSTANCE = new ClientWeather();
    /** The noise in the volumetric shader repeats after this many blocks. */
    public static final double DRIFT_PERIOD = 3072.0;

    private final ZoneMap map = new ZoneMap();
    private final StormEvents events = new StormEvents();
    private final WeatherParticles particles = new WeatherParticles();
    private final WeatherSounds sounds = new WeatherSounds();

    private ClientLevel level;
    private ZoneWeather[] zones;
    private long seed;
    private boolean fresh;

    private final float[] intensity = new float[ZONES];
    private final float[] gust = new float[ZONES];
    private final float[] windX = new float[ZONES];
    private final float[] windZ = new float[ZONES];
    private final float[] cover = new float[ZONES];
    private final float[] target = new float[ZONES];
    /** Share of each zone at the camera, now and one tick ago. */
    private final float[] share = new float[ZONES];
    private final float[] previousShare = new float[ZONES];
    private final double[] drift = new double[3];
    private final double[] previousDrift = new double[3];
    private float shelter;
    private float previousShelter;
    private int openRays;
    private int ray;

    private ClientWeather() {
    }

    public static ClientWeather get() {
        return INSTANCE;
    }

    public static void receive(WeatherPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && WeatherZones.isNether(level)) {
            INSTANCE.bind(level);
            INSTANCE.fresh |= INSTANCE.zones == null;
            INSTANCE.zones = packet.zones();
            INSTANCE.seed = packet.seed();
        }
    }

    private void bind(ClientLevel newLevel) {
        if (level != newLevel) {
            level = newLevel;
            zones = null;
            map.invalidate();
            events.clear();
            particles.clear();
            sounds.stop();
        }
    }

    /** True while the player is in the Nether of a server that runs this mod. */
    public boolean isActive() {
        return zones != null && level != null && level == Minecraft.getInstance().level;
    }

    public void tick(Minecraft minecraft) {
        bind(minecraft.level);
        if (!isActive() || minecraft.player == null || minecraft.isPaused()) {
            return;
        }
        long time = level.getGameTime();
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        map.update(level, camera);
        updateZones(time);
        updateShare(camera);
        updateShelter(minecraft, camera);
        StormEvents.Flash flash = events.tick(this, camera, time);
        if (flash != null) {
            sounds.rumble(minecraft, flash, camera);
        }
        particles.tick(minecraft, level, this, camera);
        sounds.tick(minecraft, this);
        fresh = false;
    }

    private void updateZones(long time) {
        for (int i = 0; i < ZONES; i++) {
            WeatherZone zone = WeatherZone.byIndex(i);
            float value = zones[i].intensity(time);
            intensity[i] = value;
            gust[i] = WindModel.gust(zone, seed, time, value);
            float speed = WindModel.speed(zone, seed, time, value);
            float angle = WindModel.angle(zone, seed, time);
            windX[i] = Mth.cos(angle) * speed;
            windZ[i] = Mth.sin(angle) * speed;
            // Deposits build up over a couple of minutes of storm and are blown away again afterwards.
            float goal = storminess(value);
            cover[i] = fresh ? goal : Mth.approach(cover[i], goal, goal > cover[i] ? 1.0F / 1600.0F : 1.0F / 2600.0F);
        }
    }

    private void updateShare(Vec3 camera) {
        map.sample(camera.x, camera.z, target);
        System.arraycopy(drift, 0, previousDrift, 0, 3);
        System.arraycopy(share, 0, previousShare, 0, ZONES);
        float x = 0.0F;
        float z = 0.0F;
        for (int i = 0; i < ZONES; i++) {
            // Smoothed in time as well, for teleports and fast travel.
            share[i] = fresh ? target[i] : share[i] + (target[i] - share[i]) * 0.08F;
            previousShare[i] = fresh ? share[i] : previousShare[i];
            x += share[i] * windX[i];
            z += share[i] * windZ[i];
        }
        drift[0] += x * 0.8;
        drift[1] -= 0.012;
        drift[2] += z * 0.8;
        for (int i = 0; i < 3; i++) {
            // Wrap both values together, or the interpolation between them would race across the whole period.
            if (Math.abs(drift[i]) > DRIFT_PERIOD) {
                double shift = Math.copySign(DRIFT_PERIOD, drift[i]);
                drift[i] -= shift;
                previousDrift[i] -= shift;
            }
        }
    }

    /** Casts one ray per tick in 16 directions; indoors nearly all of them end close by. */
    private void updateShelter(Minecraft minecraft, Vec3 camera) {
        float height = 1.0F - (ray + 0.5F) / 8.0F;
        float angle = ray * 2.3999632F;
        float flat = Mth.sqrt(1.0F - height * height);
        Vec3 end = camera.add(Mth.cos(angle) * flat * 14.0, height * 14.0, Mth.sin(angle) * flat * 14.0);
        if (level.clip(new ClipContext(camera, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                minecraft.player)).getType() == HitResult.Type.MISS) {
            openRays |= 1 << ray;
        } else {
            openRays &= ~(1 << ray);
        }
        ray = (ray + 1) % 16;
        previousShelter = shelter;
        float open = Mth.clamp((Integer.bitCount(openRays) - 0.5F) / 3.0F, 0.0F, 1.0F);
        shelter = fresh ? 0.0F : shelter + (1.0F - open - shelter) * 0.05F;
    }

    // ---- queries ---------------------------------------------------------------------------------------------------

    /** 0 up to light weather, rising smoothly to 1 in a full storm. */
    public static float storminess(float intensity) {
        float t = Mth.clamp((intensity - 0.28F) / 0.72F, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    public ZoneMap map() {
        return map;
    }

    public StormEvents events() {
        return events;
    }

    public WeatherParticles particles() {
        return particles;
    }

    public long seed() {
        return seed;
    }

    public double time(float partialTick) {
        return level.getGameTime() + (double) partialTick;
    }

    public float intensity(int zone) {
        return intensity[zone];
    }

    public float gust(int zone) {
        return gust[zone];
    }

    public float windX(int zone) {
        return windX[zone];
    }

    public float windZ(int zone) {
        return windZ[zone];
    }

    public float cover(int zone) {
        return cover[zone];
    }

    public float share(int zone, float partialTick) {
        return Mth.lerp(partialTick, previousShare[zone], share[zone]);
    }

    public double drift(int axis, float partialTick) {
        return Mth.lerp(partialTick, previousDrift[axis], drift[axis]);
    }

    /** 0 in the open, 1 inside a closed room. */
    public float shelter(float partialTick) {
        return Mth.lerp(partialTick, previousShelter, shelter);
    }

    /** Light of all current flashes as felt at the camera, 0..1. */
    public float flashAtCamera(Vec3 camera, float partialTick) {
        float light = 0.0F;
        boolean reduced = ClientConfig.REDUCE_FLASHES.get();
        for (StormEvents.Flash flash : events.flashes()) {
            double distance = camera.distanceTo(new Vec3(flash.x(), flash.y(), flash.z()));
            light += flash.light(time(partialTick), reduced) * (float) (1.0 / (1.0 + distance * distance / 900.0));
        }
        return Math.min(1.0F, light);
    }
}
