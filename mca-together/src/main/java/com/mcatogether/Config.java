package com.mcatogether;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/mcatogether-common.toml */
public final class Config {
    static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue DOORS;
    public static final ForgeConfigSpec.BooleanValue MEALS;
    public static final ForgeConfigSpec.BooleanValue COOKING;
    public static final ForgeConfigSpec.BooleanValue TAVERNS;
    public static final ForgeConfigSpec.BooleanValue TOILET;
    public static final ForgeConfigSpec.BooleanValue TOILET_SOUNDS;
    public static final ForgeConfigSpec.BooleanValue FARTS;
    public static final ForgeConfigSpec.BooleanValue BEDS;
    public static final ForgeConfigSpec.BooleanValue PAJAMAS;
    public static final ForgeConfigSpec.BooleanValue SHOPS;
    public static final ForgeConfigSpec.IntValue SHOP_SHARE;
    public static final ForgeConfigSpec.BooleanValue INVITES;
    public static final ForgeConfigSpec.IntValue LIKES;
    public static final ForgeConfigSpec.BooleanValue REMARKS;
    public static final ForgeConfigSpec.IntValue REMARK_SECONDS;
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
        COOKING = builder.comment("They cook before they eat: with stove, pot and skillet of Farmer's Delight, which they take away again. Then they look for a chair at a table.").define("everyday.cooking", true);
        TAVERNS = builder.comment("A tavern in every new village that has room for it. Needs MrCrayfish's Furniture Mod for the chairs and tables.").define("tavern.villages", true);
        TOILET = builder.comment("Adult MCA villagers use the toilet: once a day small, once a day big, at different times.").define("everyday.toilet", true);
        PREGNANCY = builder.comment("A child needs its time; otherwise the baby is there at once, as in MCA.").define("family.pregnancy", true);
        PREGNANCY_DAYS = builder.comment("Days until the birth.").defineInRange("family.days", 10, 1, 100);
        BABY_SECONDS = builder.comment("Seconds that a parent keeps the baby before it is given to the player.").defineInRange("family.holdSeconds", 60, 5, 1200);
        PAJAMAS = builder.comment("MCA villagers are seen in pajamas while they sleep.").define("everyday.pajamas", true);
        SHOPS = builder.comment("Cloth shops in new villages.").define("shop.villages", true);
        SHOP_SHARE = builder.comment("How many of 100 houses would be a cloth shop. There is never more than one in a village.").defineInRange("shop.housesShare", 7, 1, 80);
        INVITES = builder.comment("The partner asks now and then to go to the cloth shop together.").define("shop.invites", true);
        LIKES = builder.comment("How many of 100 outfits somebody likes. What they wished for they always like.").defineInRange("shop.likes", 60, 0, 100);
        REMARKS = builder.comment("Villagers say something about what they see and what happens near them.").define("remarks.enabled", true);
        REMARK_SECONDS = builder.comment("A player hears such a remark at most once in this many seconds.").defineInRange("remarks.pauseSeconds", 45, 5, 3600);
        BEDS = builder.comment("Villagers without a usable bed look for a free one at night.").define("everyday.findBeds", true);
        TOILET_SOUNDS = builder.comment("They can be heard: drops, plops, straining and relief.").define("everyday.toiletSounds", true);
        FARTS = builder.comment("Wind: the fuller they are, the more often.").define("everyday.farts", true);
        TOILET_SECONDS = builder.comment("How long that takes.").defineInRange("everyday.toiletSeconds", 30, 5, 120);
        VANISH_SECONDS = builder.comment("Seconds that a puddle or a heap stays. Needs Realistic Life.").defineInRange("everyday.traceSeconds", 180, 5, 3600);
        PAUSE = builder.comment("Minutes until the same interaction gives hearts again.").defineInRange("together.minutesBetweenHearts", 5, 0, 1000);
        SPEC = builder.build();
    }

    private Config() {
    }
}
