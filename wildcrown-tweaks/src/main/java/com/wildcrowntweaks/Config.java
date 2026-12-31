package com.wildcrowntweaks;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/wildcrowntweaks-common.toml */
public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue CREEPERS_KEEP_BLOCKS;
    public static final ForgeConfigSpec.BooleanValue CREEPERS_PEACEFUL_BY_DAY;
    public static final ForgeConfigSpec.BooleanValue CREEPER_FAMILIES;
    public static final ForgeConfigSpec.IntValue CREEPER_FAMILY_PAUSE;
    public static final ForgeConfigSpec.IntValue CREEPERS_NEARBY;
    public static final ForgeConfigSpec.IntValue BABY_GROWS_UP;
    public static final ForgeConfigSpec.BooleanValue ANIMALIUM_AGAINST_BANDITS;
    public static final ForgeConfigSpec.BooleanValue FEMALE_VOICE;

    static {
        var builder = new ForgeConfigSpec.Builder();
        CREEPERS_KEEP_BLOCKS = builder.comment("Explosions of creepers hurt, but break no blocks.").define("creepers.keepBlocks", true);
        CREEPERS_PEACEFUL_BY_DAY = builder.comment("Creepers do not attack players by day.").define("creepers.peacefulByDay", true);
        CREEPER_FAMILIES = builder.comment("By day two creepers can hop around each other and get a baby.").define("creepers.families", true);
        CREEPER_FAMILY_PAUSE = builder.comment("Pause of a creeper after a baby, in seconds.").defineInRange("creepers.familyPauseSeconds", 600, 10, 86400);
        CREEPERS_NEARBY = builder.comment("No more babies with this many creepers within 32 blocks.").defineInRange("creepers.mostNearby", 6, 2, 100);
        BABY_GROWS_UP = builder.comment("Time until a baby creeper has grown up, in seconds.").defineInRange("creepers.babyGrowsUpSeconds", 1200, 10, 86400);
        ANIMALIUM_AGAINST_BANDITS = builder.comment("Animals of Animalium attack everything in the entity tag wildcrowntweaks:bandits.").define("animalium.attackBandits", true);
        FEMALE_VOICE = builder.comment("Women of Minecraft Comes Alive cough with a female voice in KeepItHealthy.").define("voice.female", true);
        SPEC = builder.build();
    }

    private Config() {
    }
}
