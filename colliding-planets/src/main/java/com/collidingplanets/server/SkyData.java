package com.collidingplanets.server;

import com.collidingplanets.config.CommonConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.event.EventPicker;
import com.collidingplanets.network.SkyState;
import com.collidingplanets.sky.Countdown;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The clock of the catastrophe. Saved with the world, one for all dimensions. */
public final class SkyData extends SavedData {
    private static final String NAME = "collidingplanets_sky";
    private static final int ATTEMPT_TICKS = 100;

    private long elapsed = -1L;
    private long lastDayTime = -1L;
    private boolean paused;
    private int finaleAge = -1;
    private int finaleLength;
    private int sinceLastEvent;
    private CosmicEvent lastEvent;
    private final List<ActiveEvent> active = new ArrayList<>();
    private final Map<CosmicEvent, Long> lastSeen = new EnumMap<>(CosmicEvent.class);

    public static SkyData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SkyData::load, SkyData::new, NAME);
    }

    /** One server tick. Returns true when the players need to hear about it at once. */
    boolean tick(long dayTime, RandomSource random) {
        boolean news = false;
        long step = 0L;
        if (elapsed < 0L) {
            elapsed = Math.floorMod(dayTime, (long) Countdown.DAY_TICKS);
            news = true;
        } else if (!paused) {
            step = Countdown.advance(lastDayTime, dayTime);
            elapsed += step;
            news = step > 1L;
        }
        lastDayTime = dayTime;
        setDirty();
        int before = active.size();
        // The close moon is counted in days, so sleeping shortens it; everything else runs in real time.
        int days = (int) Math.min(step, Integer.MAX_VALUE / 2);
        active.replaceAll(a -> a.older(a.event() == CosmicEvent.CLOSE_MOON ? days : 1));
        active.removeIf(ActiveEvent::isOver);
        news |= before != active.size();
        if (finaleAge >= 0) {
            if (finaleAge < finaleLength) {
                finaleAge++;
            }
        } else if (elapsed >= Countdown.FINALE_AT) {
            startFinale();
            news = true;
        }
        sinceLastEvent++;
        if (!isFinaleRunning() && CommonConfig.EVENTS.get() && random.nextInt(ATTEMPT_TICKS) == 0) {
            news |= tryEvent(dayTime, random);
        }
        return news;
    }

    private boolean tryEvent(long dayTime, RandomSource random) {
        // The sky belongs to the night: about four times as many events begin then.
        long hour = Math.floorMod(dayTime, (long) Countdown.DAY_TICKS);
        double chance = CommonConfig.EVENTS_PER_DAY.get() * ATTEMPT_TICKS / Countdown.DAY_TICKS
                * (hour >= 13000 && hour < 22000 ? 1.9 : 0.46);
        if (sinceLastEvent < CommonConfig.MIN_GAP_SECONDS.get() * 20 || random.nextDouble() >= chance) {
            return false;
        }
        var choice = EventPicker.pick(elapsed, Math.floorMod(dayTime, (long) Countdown.DAY_TICKS), active, lastSeen,
                lastEvent, finaleAge >= 0, random);
        // A chosen small event mostly stays away. Choosing it first keeps the great events as frequent as they were.
        if (choice.isEmpty()) {
            return false;
        }
        if (!choice.get().isGrand() && random.nextDouble() * CommonConfig.SMALL_EVENTS_RARER.get() >= 1.0) {
            // The pause runs as if it had come; otherwise the next attempt would soon make up for it.
            sinceLastEvent = 0;
            return false;
        }
        start(EventPicker.create(choice.get(), random));
        return true;
    }

    /** Begins an event and lets those fade out that do not go with it. */
    void start(ActiveEvent event) {
        active.removeIf(a -> a.event() == event.event());
        active.replaceAll(a -> a.event().goesWith(event.event()) ? a : a.ending());
        active.add(event);
        lastSeen.put(event.event(), elapsed);
        lastEvent = event.event();
        sinceLastEvent = 0;
        setDirty();
    }

    /** Lets one event, or all with null, fade out. */
    int stop(CosmicEvent event) {
        int count = 0;
        for (int i = 0; i < active.size(); i++) {
            if (event == null || active.get(i).event() == event) {
                active.set(i, active.get(i).ending());
                count++;
            }
        }
        setDirty();
        return count;
    }

    void startFinale() {
        stop(null);
        finaleAge = 0;
        finaleLength = CommonConfig.FINALE_SECONDS.get() * 20;
        setDirty();
    }

    /** Jumps to the same time of day on another countdown day. Before the end of day 100 the planets are whole again. */
    void setDay(int day, long dayTime) {
        elapsed = (day - 1L) * Countdown.DAY_TICKS + Math.floorMod(dayTime, (long) Countdown.DAY_TICKS);
        lastDayTime = dayTime;
        finaleAge = -1;
        lastSeen.clear();
        setDirty();
    }

    void setPaused(boolean paused) {
        this.paused = paused;
        setDirty();
    }

    public boolean isPaused() {
        return paused;
    }

    public boolean isFinaleRunning() {
        return finaleAge >= 0 && finaleAge < finaleLength;
    }

    public boolean isOver() {
        return finaleAge >= 0 && finaleAge >= finaleLength;
    }

    public long elapsed() {
        return elapsed;
    }

    public List<ActiveEvent> active() {
        return List.copyOf(active);
    }

    public SkyState state(boolean clockRuns) {
        return new SkyState(Math.max(0L, elapsed), clockRuns && !paused, finaleAge, finaleLength, List.copyOf(active));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("elapsed", elapsed);
        tag.putLong("lastDayTime", lastDayTime);
        tag.putBoolean("paused", paused);
        tag.putInt("finaleAge", finaleAge);
        tag.putInt("finaleLength", finaleLength);
        tag.putInt("sinceLastEvent", sinceLastEvent);
        if (lastEvent != null) {
            tag.putString("lastEvent", lastEvent.id());
        }
        ListTag list = new ListTag();
        active.forEach(a -> list.add(a.save()));
        tag.put("active", list);
        CompoundTag seen = new CompoundTag();
        lastSeen.forEach((e, t) -> seen.putLong(e.id(), t));
        tag.put("lastSeen", seen);
        return tag;
    }

    static SkyData load(CompoundTag tag) {
        SkyData data = new SkyData();
        data.elapsed = tag.getLong("elapsed");
        data.lastDayTime = tag.getLong("lastDayTime");
        data.paused = tag.getBoolean("paused");
        data.finaleAge = tag.getInt("finaleAge");
        data.finaleLength = tag.getInt("finaleLength");
        data.sinceLastEvent = tag.getInt("sinceLastEvent");
        data.lastEvent = CosmicEvent.byId(tag.getString("lastEvent")).orElse(null);
        for (Tag t : tag.getList("active", Tag.TAG_COMPOUND)) {
            ActiveEvent.load((CompoundTag) t).ifPresent(data.active::add);
        }
        CompoundTag seen = tag.getCompound("lastSeen");
        for (String key : seen.getAllKeys()) {
            CosmicEvent.byId(key).ifPresent(e -> data.lastSeen.put(e, seen.getLong(key)));
        }
        return data;
    }
}
