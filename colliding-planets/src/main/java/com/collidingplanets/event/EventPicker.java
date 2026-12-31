package com.collidingplanets.event;

import com.collidingplanets.config.CommonConfig;
import com.collidingplanets.config.CommonConfig.EventSettings;
import com.collidingplanets.sky.Countdown;
import net.minecraft.util.RandomSource;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** Chooses the next event. It only looks at numbers and never at the world. */
public final class EventPicker {
    private EventPicker() {
    }

    /**
     * @param lastSeen countdown tick at which each event last began
     * @param last     the event that began most recently, never chosen twice in a row
     */
    public static Optional<CosmicEvent> pick(long elapsed, long timeOfDay, Collection<ActiveEvent> active,
                                             Map<CosmicEvent, Long> lastSeen, CosmicEvent last, boolean planetsGone,
                                             RandomSource random) {
        double total = 0.0;
        double[] weights = new double[CosmicEvent.values().length];
        for (CosmicEvent e : CosmicEvent.values()) {
            if (e != last && isPossible(e, elapsed, timeOfDay, active, lastSeen, planetsGone)) {
                weights[e.ordinal()] = weight(e, elapsed);
                total += weights[e.ordinal()];
            }
        }
        double roll = random.nextDouble() * total;
        for (CosmicEvent e : CosmicEvent.values()) {
            roll -= weights[e.ordinal()];
            if (weights[e.ordinal()] > 0.0 && roll < 0.0) {
                return Optional.of(e);
            }
        }
        return Optional.empty();
    }

    static boolean isPossible(CosmicEvent e, long elapsed, long timeOfDay, Collection<ActiveEvent> active,
                              Map<CosmicEvent, Long> lastSeen, boolean planetsGone) {
        EventSettings settings = CommonConfig.of(e);
        if (!settings.enabled().get() || Countdown.exactDay(elapsed) < settings.unlockDay().get()
                || !e.when().fits(timeOfDay) || planetsGone && e.needsPlanets()) {
            return false;
        }
        Long seen = lastSeen.get(e);
        double pause = settings.cooldownDays().get() * (e.isGrand() ? 1.0 : CommonConfig.SMALL_EVENTS_RARER.get());
        if (seen != null && elapsed - seen < pause * Countdown.DAY_TICKS) {
            return false;
        }
        if (e.rarity().ordinal() >= Rarity.RARE.ordinal()) {
            // Something this special pushes common events aside; they fade out when it begins.
            return active.stream().allMatch(a -> a.event().goesWith(e) || a.event().rarity() == Rarity.COMMON)
                    && hasRoom(e, active.stream().filter(a -> a.event().goesWith(e)).toList());
        }
        return active.stream().allMatch(a -> a.event().goesWith(e)) && hasRoom(e, active);
    }

    private static boolean hasRoom(CosmicEvent e, Collection<ActiveEvent> active) {
        return e == CosmicEvent.CLOSE_MOON
                || active.stream().filter(a -> a.event() != CosmicEvent.CLOSE_MOON).count() < CommonConfig.MAX_TOGETHER.get();
    }

    /** The configured probability, growing towards day 100 for the events that the planets cause. */
    public static double weight(CosmicEvent e, long elapsed) {
        double progress = Math.min(1.0, (Countdown.exactDay(elapsed) - 1.0) / (Countdown.DAYS - 1.0));
        // Small events used to block each other often, which left more of the choices to the great ones. This gives it back.
        double fair = e.isGrand() ? 1.0 + 0.17 * Math.min(4.0, CommonConfig.SMALL_EVENTS_RARER.get() - 1.0) : 1.0;
        return fair * CommonConfig.of(e).weight().get()
                * (1.0 + e.growth() * CommonConfig.APPROACH_FACTOR.get() * progress * progress);
    }

    public static ActiveEvent create(CosmicEvent e, RandomSource random) {
        EventSettings settings = CommonConfig.of(e);
        int min = settings.minSeconds().get();
        int max = Math.max(min, settings.maxSeconds().get());
        return new ActiveEvent(e, random.nextLong(), 0, 20 * (min + random.nextInt(max - min + 1)));
    }
}
