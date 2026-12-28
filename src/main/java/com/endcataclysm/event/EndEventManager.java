package com.endcataclysm.event;

import com.endcataclysm.EndCataclysm;
import com.endcataclysm.config.CommonConfig;
import com.endcataclysm.network.ECNetwork;
import com.endcataclysm.network.LightningPacket;
import com.endcataclysm.network.SyncEventsPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Central authority over all events. One instance lives in The End's saved data, so running events survive a restart.
 * It only decides <em>what</em> happens; every visible or audible effect is produced by the clients. Nothing in here
 * writes to the world.
 */
public final class EndEventManager extends SavedData {
    private static final String DATA_NAME = "endcataclysm_events";
    private static final double LIGHTNING_RADIUS = 384.0;

    private final List<ActiveEndEvent> active = new ArrayList<>();
    private long nextRollTime = -1;
    private long calmUntil;
    private long nextStrikeTime;

    /** Must only be called with The End; see {@link #isEnd}. */
    public static EndEventManager get(ServerLevel end) {
        if (!isEnd(end)) {
            throw new IllegalArgumentException("End Cataclysm events are exclusive to The End, got " + end.dimension());
        }
        return end.getDataStorage().computeIfAbsent(EndEventManager::load, EndEventManager::new, DATA_NAME);
    }

    public static boolean isEnd(Level level) {
        return level.dimension() == Level.END;
    }

    public List<ActiveEndEvent> activeEvents() {
        return List.copyOf(active);
    }

    public void tick(ServerLevel end) {
        long now = end.getGameTime();
        if (!active.isEmpty()) {
            boolean ended = active.removeIf(event ->
                    event.isExpired(now) || !CommonConfig.settings(event.type()).enabled().get());
            if (ended) {
                onEventsEnded(now);
            }
            if (isActive(EndEventType.END_STORM)) {
                tickLightning(end, now);
            }
        }

        long interval = CommonConfig.CHECK_INTERVAL_SECONDS.get() * 20L;
        if (nextRollTime < 0 || nextRollTime > now + interval) {
            nextRollTime = now + interval;
        }
        if (now >= nextRollTime) {
            nextRollTime = now + interval;
            if (CommonConfig.RANDOM_EVENTS.get() && !end.players().isEmpty() && now >= calmUntil && hasFreeSlot()) {
                rollRandomEvent(end);
            }
        }
    }

    private boolean hasFreeSlot() {
        return active.size() < (CommonConfig.ALLOW_OVERLAP.get() ? CommonConfig.MAX_SIMULTANEOUS.get() : 1);
    }

    private void rollRandomEvent(ServerLevel end) {
        RandomSource random = end.getRandom();
        EndEventType type = EventScheduler.pick(
                candidate -> !isActive(candidate) && CommonConfig.settings(candidate).enabled().get(),
                candidate -> CommonConfig.settings(candidate).chance().get(),
                random::nextDouble);
        if (type != null) {
            start(end, type, randomDuration(type, random), randomSeverity(type, random));
        }
    }

    public static int randomDuration(EndEventType type, RandomSource random) {
        CommonConfig.EventSettings settings = CommonConfig.settings(type);
        return EventScheduler.durationTicks(settings.minSeconds().get(), settings.maxSeconds().get(),
                random.nextDouble());
    }

    public static QuakeSeverity randomSeverity(EndEventType type, RandomSource random) {
        return type != EndEventType.END_QUAKE ? QuakeSeverity.MINOR : QuakeSeverity.pick(
                CommonConfig.WEIGHT_MINOR.get(), CommonConfig.WEIGHT_MODERATE.get(), CommonConfig.WEIGHT_SEVERE.get(),
                random.nextDouble());
    }

    /**
     * Starts an event. Without overlap the running events give way to it; with overlap only an event of the same type,
     * or the oldest one when all slots are taken, is replaced.
     */
    public ActiveEndEvent start(ServerLevel end, EndEventType type, int durationTicks, QuakeSeverity severity) {
        if (CommonConfig.ALLOW_OVERLAP.get()) {
            active.removeIf(event -> event.type() == type);
            while (!hasFreeSlot()) {
                active.remove(0);
            }
        } else {
            active.clear();
        }
        long now = end.getGameTime();
        ActiveEndEvent event = new ActiveEndEvent(type, now, Math.max(1, durationTicks), end.getRandom().nextLong(),
                type == EndEventType.END_QUAKE ? severity.ordinal() : 0);
        active.add(event);
        if (type == EndEventType.END_STORM) {
            nextStrikeTime = now + 140;
        }
        setDirty();
        broadcast();
        EndCataclysm.LOGGER.debug("Started {} for {} ticks", type.id(), event.duration());
        return event;
    }

    /** @param type the event to stop, or {@code null} for all. @return number of events stopped */
    public int stop(ServerLevel end, EndEventType type) {
        int before = active.size();
        active.removeIf(event -> type == null || event.type() == type);
        int stopped = before - active.size();
        if (stopped > 0) {
            onEventsEnded(end.getGameTime());
        }
        return stopped;
    }

    public void syncTo(ServerPlayer player) {
        ECNetwork.sendTo(player, new SyncEventsPacket(activeEvents()));
    }

    private boolean isActive(EndEventType type) {
        for (ActiveEndEvent event : active) {
            if (event.type() == type) {
                return true;
            }
        }
        return false;
    }

    private void onEventsEnded(long now) {
        calmUntil = now + CommonConfig.COOLDOWN_SECONDS.get() * 20L;
        setDirty();
        broadcast();
    }

    private void broadcast() {
        ECNetwork.sendToEnd(new SyncEventsPacket(activeEvents()));
    }

    /** Chooses where bolts appear. The server decides so that nearby players see the same bolt in the same place. */
    private void tickLightning(ServerLevel end, long now) {
        if (now < nextStrikeTime) {
            return;
        }
        RandomSource random = end.getRandom();
        int min = CommonConfig.LIGHTNING_MIN_TICKS.get();
        int max = CommonConfig.LIGHTNING_MAX_TICKS.get();
        nextStrikeTime = now + Mth.nextInt(random, Math.min(min, max), Math.max(min, max));

        for (ServerPlayer player : end.players()) {
            if (isNearEarlierPlayer(end, player)) {
                continue;
            }
            float angle = random.nextFloat() * Mth.TWO_PI;
            double distance = 28.0 + random.nextDouble() * 120.0;
            double x = player.getX() + Mth.cos(angle) * distance;
            double z = player.getZ() + Mth.sin(angle) * distance;
            ECNetwork.sendLightning(end, new LightningPacket(x, strikeHeight(end, player, x, z), z, random.nextLong()),
                    LIGHTNING_RADIUS);
        }
    }

    /** Groups of players share one bolt instead of multiplying the number of strikes. */
    private static boolean isNearEarlierPlayer(ServerLevel end, ServerPlayer player) {
        for (ServerPlayer other : end.players()) {
            if (other == player) {
                return false;
            }
            if (other.distanceToSqr(player) < 128.0 * 128.0) {
                return true;
            }
        }
        return false;
    }

    private static double strikeHeight(ServerLevel end, ServerPlayer player, double x, double z) {
        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);
        // Never touch an unloaded chunk: asking for its height would generate it.
        if (end.hasChunk(blockX >> 4, blockZ >> 4)) {
            int height = end.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
            if (height > end.getMinBuildHeight()) {
                return height;
            }
        }
        return player.getY() - 50.0;
    }

    private static EndEventManager load(CompoundTag tag) {
        EndEventManager manager = new EndEventManager();
        manager.calmUntil = tag.getLong("CalmUntil");
        ListTag list = tag.getList("Active", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ActiveEndEvent event = ActiveEndEvent.load(list.getCompound(i));
            if (event != null) {
                manager.active.add(event);
            }
        }
        return manager;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("CalmUntil", calmUntil);
        ListTag list = new ListTag();
        for (ActiveEndEvent event : active) {
            list.add(event.save());
        }
        tag.put("Active", list);
        return tag;
    }
}
