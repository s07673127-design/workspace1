package com.netherweather.client;

import com.netherweather.weather.WeatherZone;
import com.netherweather.weather.WindModel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Flashes and vortices. The world is divided into cells and time into slots; a hash of both with the shared seed decides
 * what happens where. All players therefore see the same events, near and far, without any packet.
 */
public final class StormEvents {
    private static final int FLASH_SLOT = 110;
    private static final int FLASH_CELL = 72;
    private static final int FLASH_TICKS = 18;
    private static final int VORTEX_SLOT = 620;
    private static final int VORTEX_CELL = 88;
    private static final float STORM_THRESHOLD = 0.7F;
    /** The shaders have room for two of each. */
    public static final int MAX_VISIBLE = 2;

    private final List<Flash> flashes = new ArrayList<>();
    private final List<Vortex> vortices = new ArrayList<>();

    public record Flash(double x, double y, double z, int zone, double start, float power) {
        /** Double pulse with a soft tail, or one slow faint swell for sensitive players. */
        public float light(double time, boolean reduced) {
            float t = (float) (time - start);
            if (t < 0.0F || t > FLASH_TICKS) {
                return 0.0F;
            }
            if (reduced) {
                return 0.22F * power * Mth.sin(t / FLASH_TICKS * Mth.PI);
            }
            float first = t < 1.0F ? t : (float) Math.exp(-(t - 1.0F) * 0.75F);
            float second = t < 5.0F ? 0.0F : 0.8F * (float) Math.exp(-(t - 5.0F) * 0.38F);
            return power * Math.max(first, second) * Mth.clamp((FLASH_TICKS - t) / 4.0F, 0.0F, 1.0F);
        }
    }

    public record Vortex(double x, double z, int zone, double start, double seenSince, boolean clockwise) {
        public float power(double time) {
            float t = (float) ((time - start) / VORTEX_SLOT);
            // Someone arriving halfway sees the formation grow instead of pop up.
            float seen = Mth.clamp((float) (time - seenSince) / 60.0F, 0.0F, 1.0F);
            return t <= 0.0F || t >= 1.0F ? 0.0F : seen * Math.min(1.0F, 1.8F * Mth.sin(t * Mth.PI));
        }

        /** Formations wander around their origin. */
        public double x(double time) {
            return x + 9.0 * Math.sin((time - start) * 0.011);
        }

        public double z(double time) {
            return z + 9.0 * Math.cos((time - start) * 0.008);
        }
    }

    public List<Flash> flashes() {
        return flashes;
    }

    public List<Vortex> vortices() {
        return vortices;
    }

    public void clear() {
        flashes.clear();
        vortices.clear();
    }

    /** @return the flash that started in this tick, or {@code null} */
    public Flash tick(ClientWeather weather, Vec3 camera, long time) {
        flashes.removeIf(flash -> time > flash.start() + FLASH_TICKS);
        vortices.removeIf(vortex -> time > vortex.start() + VORTEX_SLOT || weather.intensity(vortex.zone()) < 0.5F);
        Flash started = null;
        long flashSlot = Math.floorDiv(time, FLASH_SLOT);
        long vortexSlot = Math.floorDiv(time, VORTEX_SLOT);
        // Only the exact start tick matters for flashes, the first ticks of a slot (or a late arrival) for vortices.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Flash flash = flash(weather, camera, time, flashSlot, dx, dz);
                if (flash != null) {
                    flashes.add(flash);
                    started = flash;
                }
                if (time % 20 == 0) {
                    vortex(weather, camera, time, vortexSlot, dx, dz);
                }
            }
        }
        flashes.sort(Comparator.comparingDouble(flash -> distance(flash.x(), flash.z(), camera)));
        vortices.sort(Comparator.comparingDouble(vortex -> distance(vortex.x(), vortex.z(), camera)));
        return started;
    }

    private static Flash flash(ClientWeather weather, Vec3 camera, long time, long slot, int dx, int dz) {
        int cellX = Mth.floorDiv(Mth.floor(camera.x), FLASH_CELL) + dx;
        int cellZ = Mth.floorDiv(Mth.floor(camera.z), FLASH_CELL) + dz;
        long key = key(weather.seed() ^ 0x71L, cellX, cellZ);
        int delay = (int) (WindModel.hash(key, slot * 8) * (FLASH_SLOT - 1));
        if (time != slot * FLASH_SLOT + delay) {
            return null;
        }
        double x = (cellX + WindModel.hash(key, slot * 8 + 1)) * FLASH_CELL;
        double z = (cellZ + WindModel.hash(key, slot * 8 + 2)) * FLASH_CELL;
        int zone = weather.map().zoneAt(x, z);
        if (zone < 0 || weather.intensity(zone) < STORM_THRESHOLD
                || WindModel.hash(key, slot * 8 + 3) > WeatherZone.byIndex(zone).flashChance()) {
            return null;
        }
        return new Flash(x, 48.0 + 52.0 * WindModel.hash(key, slot * 8 + 4), z, zone, time,
                0.6F + 0.4F * WindModel.hash(key, slot * 8 + 5));
    }

    private void vortex(ClientWeather weather, Vec3 camera, long time, long slot, int dx, int dz) {
        int cellX = Mth.floorDiv(Mth.floor(camera.x), VORTEX_CELL) + dx;
        int cellZ = Mth.floorDiv(Mth.floor(camera.z), VORTEX_CELL) + dz;
        long key = key(weather.seed() ^ 0x72L, cellX, cellZ);
        double x = (cellX + 0.2 + 0.6 * WindModel.hash(key, slot * 8 + 1)) * VORTEX_CELL;
        double z = (cellZ + 0.2 + 0.6 * WindModel.hash(key, slot * 8 + 2)) * VORTEX_CELL;
        double start = slot * (double) VORTEX_SLOT;
        int zone = weather.map().zoneAt(x, z);
        if (zone < 0 || weather.intensity(zone) < STORM_THRESHOLD
                || WindModel.hash(key, slot * 8 + 3) > WeatherZone.byIndex(zone).vortexChance()) {
            return;
        }
        for (Vortex vortex : vortices) {
            if (vortex.start() == start && vortex.x() == x && vortex.z() == z) {
                return;
            }
        }
        vortices.add(new Vortex(x, z, zone, start, time, WindModel.hash(key, slot * 8 + 4) < 0.5F));
    }

    private static long key(long seed, int x, int z) {
        return seed ^ x * 341873128712L ^ z * 132897987541L;
    }

    private static double distance(double x, double z, Vec3 camera) {
        return (x - camera.x) * (x - camera.x) + (z - camera.z) * (z - camera.z);
    }
}
