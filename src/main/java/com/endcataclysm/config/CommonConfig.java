package com.endcataclysm.config;

import com.endcataclysm.event.EndEventType;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.Map;

/** Gameplay settings, read by the logical server only ({@code config/endcataclysm-common.toml}). */
public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue RANDOM_EVENTS;
    public static final ForgeConfigSpec.IntValue CHECK_INTERVAL_SECONDS;
    public static final ForgeConfigSpec.IntValue COOLDOWN_SECONDS;
    public static final ForgeConfigSpec.BooleanValue ALLOW_OVERLAP;
    public static final ForgeConfigSpec.IntValue MAX_SIMULTANEOUS;
    public static final ForgeConfigSpec.IntValue WEIGHT_MINOR;
    public static final ForgeConfigSpec.IntValue WEIGHT_MODERATE;
    public static final ForgeConfigSpec.IntValue WEIGHT_SEVERE;
    public static final ForgeConfigSpec.IntValue LIGHTNING_MIN_TICKS;
    public static final ForgeConfigSpec.IntValue LIGHTNING_MAX_TICKS;

    private static final Map<EndEventType, EventSettings> EVENTS = new EnumMap<>(EndEventType.class);

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("How events are scheduled. Events only ever occur in The End.").push("scheduler");
        RANDOM_EVENTS = builder
                .comment("Start events at random. When false, events only start through /endcataclysm start.")
                .define("randomEvents", true);
        CHECK_INTERVAL_SECONDS = builder
                .comment("Seconds between two rolls. Every event's 'chance' is applied once per roll.")
                .defineInRange("checkIntervalSeconds", 30, 1, 3600);
        COOLDOWN_SECONDS = builder
                .comment("Calm time after an event ends before a new one may start.")
                .defineInRange("cooldownSeconds", 60, 0, 86400);
        ALLOW_OVERLAP = builder
                .comment("Allow different events to run at the same time. The same event never runs twice at once.")
                .define("allowOverlap", false);
        MAX_SIMULTANEOUS = builder
                .comment("Upper limit of simultaneous events. Only used when allowOverlap is true.")
                .defineInRange("maxSimultaneousEvents", 2, 1, EndEventType.values().length);
        builder.pop();

        builder.push("events");
        for (EndEventType type : EndEventType.values()) {
            builder.push(type.id());
            EVENTS.put(type, new EventSettings(
                    builder.comment("Whether this event can occur at all.").define("enabled", true),
                    builder.comment("Chance per roll, 0.0 to 1.0.")
                            .defineInRange("chance", type.defaultChance(), 0.0, 1.0),
                    builder.comment("Shortest duration in seconds.")
                            .defineInRange("minDurationSeconds", type.defaultMinSeconds(), 5, 7200),
                    builder.comment("Longest duration in seconds.")
                            .defineInRange("maxDurationSeconds", type.defaultMaxSeconds(), 5, 7200)));
            builder.pop();
        }
        builder.pop();

        builder.comment("Relative weights of the earthquake intensity levels.").push("quakeSeverity");
        WEIGHT_MINOR = builder.defineInRange("minorWeight", 55, 0, 1000);
        WEIGHT_MODERATE = builder.defineInRange("moderateWeight", 32, 0, 1000);
        WEIGHT_SEVERE = builder.defineInRange("severeWeight", 13, 0, 1000);
        builder.pop();

        builder.comment("Time between two lightning strikes near a player during an End Storm, in ticks.")
                .push("stormLightning");
        LIGHTNING_MIN_TICKS = builder.defineInRange("minIntervalTicks", 50, 10, 12000);
        LIGHTNING_MAX_TICKS = builder.defineInRange("maxIntervalTicks", 170, 10, 12000);
        builder.pop();

        SPEC = builder.build();
    }

    private CommonConfig() {
    }

    public static EventSettings settings(EndEventType type) {
        return EVENTS.get(type);
    }

    public record EventSettings(ForgeConfigSpec.BooleanValue enabled, ForgeConfigSpec.DoubleValue chance,
                                ForgeConfigSpec.IntValue minSeconds, ForgeConfigSpec.IntValue maxSeconds) {
    }
}
