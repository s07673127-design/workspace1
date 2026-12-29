package com.enderguardian.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Rules of the world. */
public final class ServerConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue TRUST_FACTOR;
    public static final ForgeConfigSpec.BooleanValue OPEN_THE_WAY;
    public static final ForgeConfigSpec.BooleanValue VOID_RESCUE;
    public static final ForgeConfigSpec.IntValue RESCUE_COOLDOWN;
    public static final ForgeConfigSpec.IntValue HEAL_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue HEAL_AMOUNT;
    public static final ForgeConfigSpec.DoubleValue BITE_DAMAGE;
    public static final ForgeConfigSpec.IntValue SHIELD_COOLDOWN;
    public static final ForgeConfigSpec.IntValue IDLE_TALK;

    public static final ForgeConfigSpec.IntValue PLAY_PAUSE;
    public static final ForgeConfigSpec.IntValue REST_MINUTES;
    public static final ForgeConfigSpec.IntValue MEAL_PAUSE;
    public static final ForgeConfigSpec.IntValue FEED_PAUSE;
    public static final ForgeConfigSpec.BooleanValue PLANT_CHORUS;
    public static final ForgeConfigSpec.IntValue RIDE_MINUTES;
    public static final ForgeConfigSpec.DoubleValue RIDE_SPEED;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        TRUST_FACTOR = builder.comment("Multiplies all trust that is gained.").defineInRange("trustFactor", 1.0, 0.1, 10.0);
        OPEN_THE_WAY = builder.comment("After peace the dragon opens the exit portal and the first gateway, so that players can",
                "leave the End and reach the outer islands without killing her.").define("openTheWay", true);
        VOID_RESCUE = builder.comment("At the highest trust the dragon catches players who fall into the void.").define("voidRescue", true);
        RESCUE_COOLDOWN = builder.comment("Seconds until she can catch the same player again.").defineInRange("rescueCooldown", 300, 0, 86400);
        HEAL_COOLDOWN = builder.comment("Seconds until she heals the same player again by herself. Whoever asks her never has to wait.").defineInRange("healPause", 8, 0, 86400);
        HEAL_AMOUNT = builder.comment("Health points she restores (2 = one heart).").defineInRange("healAmount", 10.0, 1.0, 100.0);
        BITE_DAMAGE = builder.comment("Damage of her bite when she protects a player.").defineInRange("biteDamage", 12.0, 0.0, 200.0);
        SHIELD_COOLDOWN = builder.comment("Seconds until she can shield the same player with her wings again.")
                .defineInRange("shieldCooldown", 60, 0, 86400);
        IDLE_TALK = builder.comment("Average number of seconds between remarks she makes on her own. 0 turns them off.")
                .defineInRange("idleTalk", 240, 0, 86400);
        PLAY_PAUSE = builder.comment("Average number of seconds until she is bored and lifts a trusted player to play. 0: only when asked.")
                .defineInRange("playPause", 420, 0, 86400);
        REST_MINUTES = builder.comment("Average number of minutes until she demands that a guardian rests with her. 0: only when asked.")
                .defineInRange("restMinutes", 30, 0, 1440);
        MEAL_PAUSE = builder.comment("Average number of seconds between her meals. 0: she never eats and never plants anything.")
                .defineInRange("mealPause", 240, 0, 86400);
        FEED_PAUSE = builder.comment("Average number of seconds until she asks a player for food. 0: she never asks, but still eats from the hand.")
                .defineInRange("feedPause", 600, 0, 86400);
        PLANT_CHORUS = builder.comment("She plants up to six chorus plants on empty end stone of the main island.").define("plantChorus", true);
        RIDE_MINUTES = builder.comment("Minutes in the air on her back until she is exhausted, carries the rider home and sleeps. 0: never.")
                .defineInRange("rideMinutes", 60, 0, 1440);
        RIDE_SPEED = builder.comment("Speed with a rider, in blocks per tick.").defineInRange("rideSpeed", 1.1, 0.2, 3.0);
        SPEC = builder.build();
    }

    private ServerConfig() {
    }
}
