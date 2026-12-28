package com.endcataclysm.event;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/** Pure selection logic used by {@link EndEventManager}. */
public final class EventScheduler {
    private EventScheduler() {
    }

    /**
     * Rolls every eligible event once, rarest tier first, so a supernova is never hidden behind a more common event.
     * Several hits inside one tier are resolved uniformly.
     *
     * @param random supplies values in [0, 1)
     * @return the event to start, or {@code null}
     */
    public static EndEventType pick(Predicate<EndEventType> eligible, ToDoubleFunction<EndEventType> chance,
                                    DoubleSupplier random) {
        List<EndEventType> hits = new ArrayList<>(4);
        for (int tier = EndEventType.MAX_RARITY; tier >= 0; tier--) {
            for (EndEventType type : EndEventType.values()) {
                if (type.rarity() == tier && eligible.test(type) && random.getAsDouble() < chance.applyAsDouble(type)) {
                    hits.add(type);
                }
            }
            if (!hits.isEmpty()) {
                return hits.get((int) (random.getAsDouble() * hits.size()));
            }
        }
        return null;
    }

    /** Uniform duration in ticks. A reversed min/max pair is tolerated. */
    public static int durationTicks(int minSeconds, int maxSeconds, double roll) {
        int low = Math.min(minSeconds, maxSeconds);
        int high = Math.max(minSeconds, maxSeconds);
        return (int) Math.round((low + (high - low) * roll) * 20.0);
    }
}
