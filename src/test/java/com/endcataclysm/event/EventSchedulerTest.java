package com.endcataclysm.event;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EventSchedulerTest {
    @Test
    void ineligibleEventsAreNeverPicked() {
        Random random = new Random(1);
        for (int i = 0; i < 1000; i++) {
            assertEquals(EndEventType.END_FOG,
                    EventScheduler.pick(type -> type == EndEventType.END_FOG, type -> 1.0, random::nextDouble));
        }
        assertNull(EventScheduler.pick(type -> false, type -> 1.0, random::nextDouble));
        assertNull(EventScheduler.pick(type -> true, type -> 0.0, random::nextDouble));
    }

    @Test
    void rarestEventWinsWhenSeveralHit() {
        assertEquals(EndEventType.SUPERNOVA, EventScheduler.pick(type -> true, type -> 1.0, new Random(2)::nextDouble));
    }

    @Test
    void defaultsFollowTheIntendedRarity() {
        Random random = new Random(3);
        Map<EndEventType, Integer> counts = new EnumMap<>(EndEventType.class);
        int rolls = 400_000;
        for (int i = 0; i < rolls; i++) {
            EndEventType type = EventScheduler.pick(t -> true, EndEventType::defaultChance, random::nextDouble);
            if (type != null) {
                counts.merge(type, 1, Integer::sum);
            }
        }
        int weather = counts.get(EndEventType.END_FOG) + counts.get(EndEventType.END_RAIN)
                + counts.get(EndEventType.END_WIND) + counts.get(EndEventType.END_AURORA);
        assertTrue(weather > 3 * counts.get(EndEventType.END_STORM));
        assertTrue(counts.get(EndEventType.END_STORM) > 1.5 * counts.get(EndEventType.END_QUAKE));
        assertTrue(counts.get(EndEventType.END_QUAKE) > 4 * counts.get(EndEventType.SUPERNOVA));
        assertEquals(EndEventType.SUPERNOVA.defaultChance(),
                counts.get(EndEventType.SUPERNOVA) / (double) rolls, 0.0003);
        // Nothing within the weather tier is favoured.
        assertEquals(1.0, counts.get(EndEventType.END_FOG) / (double) counts.get(EndEventType.END_AURORA), 0.05);
    }

    @Test
    void durationsStayInRangeEvenWhenReversed() {
        assertEquals(200, EventScheduler.durationTicks(10, 20, 0.0));
        assertEquals(400, EventScheduler.durationTicks(10, 20, 1.0));
        assertEquals(200, EventScheduler.durationTicks(20, 10, 0.0));
    }

    @Test
    void severityFollowsWeights() {
        assertEquals(QuakeSeverity.MINOR, QuakeSeverity.pick(0, 0, 0, 0.5));
        assertEquals(QuakeSeverity.SEVERE, QuakeSeverity.pick(0, 0, 1, 0.0));
        assertEquals(QuakeSeverity.MODERATE, QuakeSeverity.pick(50, 50, 0, 0.75));
    }

    @Test
    void idsRoundTrip() {
        for (EndEventType type : EndEventType.values()) {
            assertSame(type, EndEventType.byId(type.id()));
        }
        assertNull(EndEventType.byId("nope"));
    }
}
