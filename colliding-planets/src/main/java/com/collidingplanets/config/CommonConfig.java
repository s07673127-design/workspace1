package com.collidingplanets.config;

import com.collidingplanets.event.CosmicEvent;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.Map;

/** Decided by the server: how often the sky does something, and what. */
public final class CommonConfig {
    /** The settings of one event. */
    public record EventSettings(ForgeConfigSpec.BooleanValue enabled, ForgeConfigSpec.DoubleValue weight,
                                ForgeConfigSpec.IntValue minSeconds, ForgeConfigSpec.IntValue maxSeconds,
                                ForgeConfigSpec.IntValue unlockDay, ForgeConfigSpec.DoubleValue cooldownDays) {
    }

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue EVENTS;
    public static final ForgeConfigSpec.DoubleValue EVENTS_PER_DAY;
    public static final ForgeConfigSpec.DoubleValue SMALL_EVENTS_RARER;
    public static final ForgeConfigSpec.IntValue MAX_TOGETHER;
    public static final ForgeConfigSpec.IntValue MIN_GAP_SECONDS;
    public static final ForgeConfigSpec.DoubleValue APPROACH_FACTOR;
    public static final ForgeConfigSpec.IntValue FINALE_SECONDS;
    private static final Map<CosmicEvent, EventSettings> BY_EVENT = new EnumMap<>(CosmicEvent.class);

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("events");
        EVENTS = b.comment("Random cosmic events").define("enabled", true);
        EVENTS_PER_DAY = b.comment("How many events begin in one Minecraft day on average")
                .defineInRange("eventsPerDay", 5.0, 0.0, 48.0);
        SMALL_EVENTS_RARER = b.comment("How many times rarer than that all events are, except the six great ones (supernova, galaxy_collision,",
                "star_collision, rogue_giant, asteroid_storm, moon_impact). Their pauses become longer too. 1 = as before version 1.2.0")
                .defineInRange("smallEventsRarer", 3.0, 1.0, 100.0);
        MAX_TOGETHER = b.comment("How many events may be in the sky at the same time. The close moon does not count.")
                .defineInRange("maxTogether", 2, 1, 6);
        MIN_GAP_SECONDS = b.comment("The shortest pause between the beginnings of two events, in seconds")
                .defineInRange("minimumGapSeconds", 45, 0, 1200);
        APPROACH_FACTOR = b.comment("How strongly the events that depend on the planets become more likely until day 100.",
                "0 = not at all, 1 = normal").defineInRange("approachFactor", 1.0, 0.0, 5.0);
        b.pop();
        b.push("finale");
        FINALE_SECONDS = b.comment("Length of the collision on day 100, in seconds").defineInRange("seconds", 240, 60, 1200);
        b.pop();
        b.comment("Every event: weight = its probability compared with the others (common about 100, uncommon 30, rare 8,",
                "extremely rare 2), its length in seconds, the first countdown day it can appear on, and how many days",
                "have to pass before it may come again.").push("event");
        for (CosmicEvent e : CosmicEvent.values()) {
            b.push(e.id());
            BY_EVENT.put(e, new EventSettings(b.define("enabled", true),
                    b.defineInRange("weight", e.weight(), 0.0, 10000.0),
                    b.defineInRange("minSeconds", e.minSeconds(), 5, 24000),
                    b.defineInRange("maxSeconds", e.maxSeconds(), 5, 24000),
                    b.defineInRange("unlockDay", e.unlockDay(), 1, 100),
                    b.defineInRange("cooldownDays", e.cooldownDays(), 0.0, 100.0)));
            b.pop();
        }
        b.pop();
        SPEC = b.build();
    }

    private CommonConfig() {
    }

    public static EventSettings of(CosmicEvent event) {
        return BY_EVENT.get(event);
    }
}
