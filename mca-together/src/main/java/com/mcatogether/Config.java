package com.mcatogether;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/mcatogether-common.toml */
public final class Config {
    static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue DOORS;
    public static final ForgeConfigSpec.BooleanValue MEALS;
    public static final ForgeConfigSpec.BooleanValue TOILET;
    public static final ForgeConfigSpec.BooleanValue TOILET_SOUNDS;
    public static final ForgeConfigSpec.BooleanValue BEDS;
    public static final ForgeConfigSpec.BooleanValue PRIVACY;
    public static final ForgeConfigSpec.BooleanValue PREGNANCY;
    public static final ForgeConfigSpec.IntValue PREGNANCY_DAYS;
    public static final ForgeConfigSpec.IntValue BABY_SECONDS;
    public static final ForgeConfigSpec.IntValue TOILET_SECONDS;
    public static final ForgeConfigSpec.IntValue VANISH_SECONDS;
    public static final ForgeConfigSpec.IntValue PAUSE;

    static {
        var builder = new ForgeConfigSpec.Builder();
        DOORS = builder.comment("Villagers close wooden doors behind them.").define("everyday.closeDoors", true);
        MEALS = builder.comment("MCA villagers eat in the morning and in the evening.").define("everyday.meals", true);
        TOILET = builder.comment("Adult MCA villagers use the toilet: once a day small, once a day big, at different times.").define("everyday.toilet", true);
        PRIVACY = builder.comment("They do not want to be watched on the toilet by anybody but their partner.").define("everyday.privacy", true);
        PREGNANCY = builder.comment("A child needs its time; otherwise the baby is there at once, as in MCA.").define("family.pregnancy", true);
        PREGNANCY_DAYS = builder.comment("Days until the birth.").defineInRange("family.days", 10, 1, 100);
        BABY_SECONDS = builder.comment("Seconds that a parent keeps the baby before it is given to the player.").defineInRange("family.holdSeconds", 60, 5, 1200);
        BEDS = builder.comment("Villagers without a usable bed look for a free one at night.").define("everyday.findBeds", true);
        TOILET_SOUNDS = builder.comment("They can be heard: drops, plops, straining and relief.").define("everyday.toiletSounds", true);
        TOILET_SECONDS = builder.comment("How long that takes.").defineInRange("everyday.toiletSeconds", 30, 5, 120);
        VANISH_SECONDS = builder.comment("Seconds that a puddle or a heap stays. Needs Realistic Life.").defineInRange("everyday.traceSeconds", 180, 5, 3600);
        PAUSE = builder.comment("Minutes until the same interaction gives hearts again.").defineInRange("together.minutesBetweenHearts", 5, 0, 1000);
        SPEC = builder.build();
    }

    private Config() {
    }
}
