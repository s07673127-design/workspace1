package com.netherweather.weather;

import com.netherweather.config.CommonConfig;
import com.netherweather.network.WeatherNetwork;
import com.netherweather.network.WeatherPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Server-side authority over the weather of all zones, stored with the Nether. It wakes up only when a stage ends and
 * tells the clients once; it never touches blocks or entities.
 */
public final class NetherWeatherManager extends SavedData {
    private static final String DATA_NAME = "netherweather";

    private final ZoneWeather[] zones = new ZoneWeather[WeatherZone.COUNT];
    private long seed;
    private long nextChange;

    public static NetherWeatherManager get(ServerLevel nether) {
        if (!WeatherZones.isNether(nether)) {
            throw new IllegalArgumentException("Nether weather requested for " + nether.dimension());
        }
        return nether.getDataStorage().computeIfAbsent(NetherWeatherManager::load, () -> create(nether), DATA_NAME);
    }

    private static NetherWeatherManager create(ServerLevel nether) {
        NetherWeatherManager manager = new NetherWeatherManager();
        RandomSource random = nether.getRandom();
        manager.seed = random.nextLong();
        long now = nether.getGameTime();
        for (WeatherZone zone : WeatherZone.values()) {
            // Staggered, so that a new world does not start with the same calm everywhere.
            int duration = Math.max(200, (int) (duration(zone, WeatherStage.CLEAR, random) * random.nextFloat()));
            manager.zones[zone.ordinal()] = ZoneWeather.calm(now, duration);
        }
        manager.schedule();
        manager.setDirty();
        return manager;
    }

    public ZoneWeather weather(WeatherZone zone) {
        return zones[zone.ordinal()];
    }

    public void tick(ServerLevel nether) {
        long now = nether.getGameTime();
        if (now < nextChange && now >= nextChange - 20L * 60 * 60 * 4) {
            return;
        }
        RandomSource random = nether.getRandom();
        boolean changed = false;
        for (WeatherZone zone : WeatherZone.values()) {
            ZoneWeather weather = weather(zone);
            if (weather.isOver(now)) {
                CommonConfig.ZoneSettings settings = CommonConfig.settings(zone);
                WeatherStage next = settings.enabled().get()
                        ? weather.stage().next(settings.stormChance().get(), random.nextDouble()) : WeatherStage.CLEAR;
                zones[zone.ordinal()] = weather.then(next, now, duration(zone, next, random));
                changed = true;
            }
        }
        schedule();
        if (changed) {
            setDirty();
            broadcast();
        }
    }

    /** Moves a zone to a stage right away; the visible change is still gradual. */
    public void set(ServerLevel nether, WeatherZone zone, WeatherStage stage, int durationTicks) {
        int duration = durationTicks > 0 ? durationTicks : duration(zone, stage, nether.getRandom());
        zones[zone.ordinal()] = weather(zone).then(stage, nether.getGameTime(), duration);
        schedule();
        setDirty();
        broadcast();
    }

    public void syncTo(ServerPlayer player) {
        WeatherNetwork.sendTo(player, new WeatherPacket(seed, zones.clone()));
    }

    private void broadcast() {
        WeatherNetwork.sendToNether(new WeatherPacket(seed, zones.clone()));
    }

    private void schedule() {
        nextChange = Long.MAX_VALUE;
        for (ZoneWeather weather : zones) {
            nextChange = Math.min(nextChange, weather.start() + weather.duration());
        }
    }

    private static int duration(WeatherZone zone, WeatherStage stage, RandomSource random) {
        CommonConfig.ZoneSettings settings = CommonConfig.settings(zone);
        return 20 * switch (stage) {
            case CLEAR -> between(random, settings.minClear().get(), settings.maxClear().get());
            case LIGHT -> between(random, settings.minLight().get(), settings.maxLight().get());
            case STORM -> between(random, settings.minStorm().get(), settings.maxStorm().get());
            case BUILDING, WEAKENING -> settings.transition().get();
        };
    }

    private static int between(RandomSource random, int a, int b) {
        return Mth.nextInt(random, Math.min(a, b), Math.max(a, b));
    }

    public static NetherWeatherManager load(CompoundTag tag) {
        NetherWeatherManager manager = new NetherWeatherManager();
        manager.seed = tag.getLong("Seed");
        for (WeatherZone zone : WeatherZone.values()) {
            CompoundTag entry = tag.getCompound(zone.id());
            int stage = Mth.clamp(entry.getInt("Stage"), 0, WeatherStage.values().length - 1);
            manager.zones[zone.ordinal()] = new ZoneWeather(WeatherStage.values()[stage], entry.getLong("Start"),
                    Math.max(1, entry.getInt("Duration")), Mth.clamp(entry.getFloat("From"), 0.0F, 1.0F));
        }
        manager.schedule();
        return manager;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("Seed", seed);
        for (WeatherZone zone : WeatherZone.values()) {
            ZoneWeather weather = weather(zone);
            CompoundTag entry = new CompoundTag();
            entry.putInt("Stage", weather.stage().ordinal());
            entry.putLong("Start", weather.start());
            entry.putInt("Duration", weather.duration());
            entry.putFloat("From", weather.from());
            tag.put(zone.id(), entry);
        }
        return tag;
    }
}
