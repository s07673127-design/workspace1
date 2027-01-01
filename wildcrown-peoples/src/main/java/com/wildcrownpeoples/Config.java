package com.wildcrownpeoples;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/wildcrownpeoples-common.toml */
public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue RAIDERS;
    public static final ForgeConfigSpec.BooleanValue SAMURAI;
    public static final ForgeConfigSpec.IntValue PAUSE;
    public static final ForgeConfigSpec.IntValue CHANCE;
    public static final ForgeConfigSpec.IntValue SMALLEST;
    public static final ForgeConfigSpec.IntValue LARGEST;
    public static final ForgeConfigSpec.IntValue TOLL_MIN;
    public static final ForgeConfigSpec.IntValue TOLL_MAX;
    public static final ForgeConfigSpec.IntValue PATIENCE;
    public static final ForgeConfigSpec.IntValue PEACE_DAYS;

    static {
        var builder = new ForgeConfigSpec.Builder();
        RAIDERS = builder.comment("Groups of desert raiders appear in deserts and badlands.").define("groups.desertRaiders", true);
        SAMURAI = builder.comment("Groups of samurai appear in biomes with cherry trees.").define("groups.samurai", true);
        PAUSE = builder.comment("Seconds between two attempts to let a group appear near a player.").defineInRange("groups.pauseSeconds", 60, 5, 86400);
        CHANCE = builder.comment("Chance of each attempt in percent.").defineInRange("groups.chancePercent", 30, 0, 100);
        SMALLEST = builder.comment("Members of the smallest group, the leader included.").defineInRange("groups.smallest", 4, 2, 20);
        LARGEST = builder.comment("Members of the largest group.").defineInRange("groups.largest", 7, 2, 30);
        TOLL_MIN = builder.comment("Least emeralds a leader asks for.").defineInRange("toll.least", 4, 1, 64);
        TOLL_MAX = builder.comment("Most emeralds a leader asks for.").defineInRange("toll.most", 12, 1, 64);
        PATIENCE = builder.comment("Seconds a leader waits for the answer before the group attacks.").defineInRange("toll.patienceSeconds", 40, 5, 600);
        PEACE_DAYS = builder.comment("Days of the game for which a paid group leaves the player alone.").defineInRange("toll.peaceDays", 3, 1, 1000);
        SPEC = builder.build();
    }

    private Config() {
    }
}
