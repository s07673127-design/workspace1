package com.wildcrowntweaks;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** config/wildcrowntweaks-common.toml */
public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue CREEPERS_KEEP_BLOCKS;
    public static final ForgeConfigSpec.BooleanValue CREEPERS_PEACEFUL_BY_DAY;
    public static final ForgeConfigSpec.BooleanValue CREEPER_FAMILIES;
    public static final ForgeConfigSpec.BooleanValue CREEPER_BABIES;
    public static final ForgeConfigSpec.IntValue CREEPER_FAMILY_PAUSE;
    public static final ForgeConfigSpec.IntValue CREEPERS_NEARBY;
    public static final ForgeConfigSpec.IntValue BABY_LIVES;
    public static final ForgeConfigSpec.IntValue BABY_GROWS_UP;
    public static final ForgeConfigSpec.BooleanValue ANIMALIUM_AGAINST_BANDITS;
    public static final ForgeConfigSpec.BooleanValue ANIMALIUM_AGAINST_PILLAGERS;
    public static final ForgeConfigSpec.BooleanValue ANIMALIUM_AGAINST_VILLAGES;
    public static final ForgeConfigSpec.BooleanValue ANIMALIUM_AGAINST_WILDLIFE;
    public static final ForgeConfigSpec.BooleanValue FEMALE_VOICE;
    public static final ForgeConfigSpec.BooleanValue ENDERMEN_KEEP_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue DEADLY_CHANCE;
    public static final ForgeConfigSpec.DoubleValue BULL_CHANCE;
    public static final ForgeConfigSpec.IntValue DEADLY_NEARBY;
    public static final ForgeConfigSpec.DoubleValue ANIMALS_EXPECT;
    public static final ForgeConfigSpec.IntValue ANIMALS_EXPECT_DAYS;

    public static final ForgeConfigSpec.BooleanValue END_ONLY_ENDERMEN;
    public static final ForgeConfigSpec.BooleanValue END_SAFE_AIR;
    public static final ForgeConfigSpec.BooleanValue END_WARM;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> END_ALLOWED;

    static {
        var builder = new ForgeConfigSpec.Builder();
        CREEPERS_KEEP_BLOCKS = builder.comment("Explosions of creepers hurt, but break no blocks.").define("creepers.keepBlocks", true);
        CREEPERS_PEACEFUL_BY_DAY = builder.comment("Creepers do not attack players by day.").define("creepers.peacefulByDay", true);
        CREEPER_FAMILIES = builder.comment("By day two creepers can hop around each other with hearts.").define("creepers.families", true);
        CREEPER_BABIES = builder.comment("They get a baby afterwards.").define("creepers.getBaby", true);
        CREEPER_FAMILY_PAUSE = builder.comment("Pause of a creeper afterwards, in seconds.").defineInRange("creepers.familyPauseSeconds", 600, 10, 86400);
        CREEPERS_NEARBY = builder.comment("Not with this many creepers within 32 blocks.").defineInRange("creepers.mostNearby", 6, 2, 100);
        BABY_LIVES = builder.comment("A baby creeper dies after this many seconds. 0: it lives and grows up.").defineInRange("creepers.babyLivesSeconds", 2, 0, 86400);
        BABY_GROWS_UP = builder.comment("Time until a baby creeper has grown up, in seconds.").defineInRange("creepers.babyGrowsUpSeconds", 1200, 10, 86400);
        ANIMALIUM_AGAINST_BANDITS = builder.comment("Animals of Animalium attack everything in the entity tag wildcrowntweaks:bandits.").define("animalium.attackBandits", true);
        ANIMALIUM_AGAINST_PILLAGERS = builder.comment("Animals of Animalium attack all illagers and everything in the entity tag wildcrowntweaks:pillagers.").define("animalium.attackPillagers", true);
        ANIMALIUM_AGAINST_VILLAGES = builder.comment("Animals of Animalium attack villagers (also those of Minecraft Comes Alive) and iron golems.").define("animalium.attackVillages", true);
        ANIMALIUM_AGAINST_WILDLIFE = builder.comment("Animals of Animalium attack the animals of Deadly Wildlife.").define("animalium.attackDeadlyWildlife", true);
        ENDERMEN_KEEP_BLOCKS = builder.comment("Endermen neither take nor place blocks.").define("endermen.keepBlocks", true);
        DEADLY_CHANCE = builder.comment("Deadly Wildlife: share of the natural appearances that are let through.").defineInRange("deadlyWildlife.chance", 0.3, 0, 1);
        BULL_CHANCE = builder.comment("The same for the bull (Cape buffalo).").defineInRange("deadlyWildlife.bullChance", 0.1, 0, 1);
        DEADLY_NEARBY = builder.comment("No more appear with this many deadly animals within 96 blocks. For the bull it is half of it.").defineInRange("deadlyWildlife.mostNearby", 4, 1, 100);
        ANIMALS_EXPECT = builder.comment("Share of bred animals that carry their young for some days first. 0: never.").defineInRange("animals.pregnant", 0.5, 0, 1);
        ANIMALS_EXPECT_DAYS = builder.comment("How many days.").defineInRange("animals.pregnantDays", 2, 1, 100);
        FEMALE_VOICE = builder.comment("Women of Minecraft Comes Alive cough (KeepItHealthy) and pant (Exhausted) with a female voice.").define("voice.female", true);
        END_ONLY_ENDERMEN = builder.comment("In the End no mobs appear but those in the list below.").define("end.onlyEndermenAndDragon", true);
        END_SAFE_AIR = builder.comment("Thin Air: the air of the End can be breathed.").define("end.safeAir", true);
        END_WARM = builder.comment("KeepItHealthy: the End is as warm as a plain at noon, so nobody catches a cold there.").define("end.warm", true);
        END_ALLOWED = builder.comment("Mobs that may appear in the End. Golems and the wither are here because players build them.")
                .defineListAllowEmpty(List.of("end.allowed"), () -> List.of("minecraft:enderman", "minecraft:ender_dragon",
                        "civilizations:enderman_elder", "enderguardian:guardian_dragon", "minecraft:iron_golem", "minecraft:snow_golem",
                        "minecraft:wither"), id -> id instanceof String);
        SPEC = builder.build();
    }

    private Config() {
    }
}
