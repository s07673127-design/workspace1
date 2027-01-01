package com.civilizations.config;

import com.civilizations.api.Profession;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

import java.util.List;

/** Gameplay rules, applied by the logical server ({@code config/civilizations-common.toml}). */
public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;

    public static final BooleanValue PIGLINS_ENABLED;
    public static final BooleanValue ENDERMEN_ENABLED;
    public static final BooleanValue GENDERS;
    public static final DoubleValue FEMALE_SHARE;
    public static final BooleanValue ENDERMAN_VOICES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DISABLED_PROFESSIONS;
    public static final DoubleValue PIGLIN_START;
    public static final DoubleValue ENDERMAN_START;
    public static final DoubleValue GAIN;
    public static final DoubleValue LOSS;
    public static final IntValue PEACE_LEVEL;
    public static final DoubleValue QUEST_REPUTATION;
    public static final DoubleValue QUEST_ITEMS;
    public static final BooleanValue REPEATABLE_QUESTS;
    public static final IntValue MAX_ACTIVE_QUESTS;
    public static final IntValue PIGLIN_TRADE_REPUTATION;
    public static final IntValue ENDERMAN_TRADE_REPUTATION;
    public static final IntValue RESTOCK_MINUTES;
    public static final DoubleValue WARRIOR_CHANCE;
    public static final DoubleValue PIGLIN_ELDER_CHANCE;
    public static final DoubleValue CAPTIVE_CHANCE;
    public static final DoubleValue ENDER_ELDER_CHANCE;
    public static final IntValue ENDER_ELDER_SPACING;
    public static final DoubleValue EYE_DISTANCE;
    public static final IntValue EYE_TICKS;
    public static final BooleanValue GENDER_DIALOGUE;
    public static final BooleanValue MEMORY_DIALOGUE;
    public static final BooleanValue RELATION_DIALOGUE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("civilizations");
        PIGLINS_ENABLED = builder.define("piglins", true);
        ENDERMEN_ENABLED = builder.define("endermen", true);
        GENDERS = builder.comment("Male and female looks, names, dialogue and trades.").define("genders", true);
        FEMALE_SHARE = builder.defineInRange("femaleShare", 0.5, 0.0, 1.0);
        ENDERMAN_VOICES = builder.comment("Endermen speak with the voices of men and women instead of the sounds of the game. Needs genders.")
                .define("endermanVoices", true);
        DISABLED_PROFESSIONS = builder.comment("Professions that are never given to newly met citizens. Piglins: warrior,",
                        "elder, guard, merchant, blacksmith, miner, hunter. Endermen: ender_elder, wanderer, sentinel,",
                        "builder, collector, scholar.")
                .defineListAllowEmpty("disabledProfessions", List.of(), value -> value instanceof String);
        builder.pop();

        builder.push("reputation");
        PIGLIN_START = builder.defineInRange("piglinStart", 20.0, 0, 100);
        ENDERMAN_START = builder.defineInRange("endermanStart", 20.0, 0, 100);
        GAIN = builder.defineInRange("gainMultiplier", 1.0, 0, 100);
        LOSS = builder.defineInRange("lossMultiplier", 1.0, 0, 100);
        PEACE_LEVEL = builder.comment("Reputation from which Piglins no longer mind missing gold armour.")
                .defineInRange("piglinPeaceReputation", 40, 0, 101);
        builder.pop();

        builder.push("quests");
        QUEST_REPUTATION = builder.comment("Multiplies the reputation of quests.").defineInRange("reputationMultiplier", 1.0, 0, 100);
        QUEST_ITEMS = builder.comment("Multiplies items and experience of quests.").defineInRange("rewardMultiplier", 1.0, 0, 64);
        REPEATABLE_QUESTS = builder.comment("Allows the quests that are marked as repeatable in their file to be repeated.")
                .define("allowRepeatable", true);
        MAX_ACTIVE_QUESTS = builder.comment("Per civilization.").defineInRange("maxActive", 3, 1, 50);
        builder.pop();

        builder.push("trading");
        PIGLIN_TRADE_REPUTATION = builder.defineInRange("piglinRequirement", 20, 0, 100);
        ENDERMAN_TRADE_REPUTATION = builder.defineInRange("endermanRequirement", 40, 0, 100);
        RESTOCK_MINUTES = builder.defineInRange("restockMinutes", 20, 1, 100000);
        EYE_DISTANCE = builder.comment("Greatest distance in blocks for trading through eye contact.")
                .defineInRange("eyeContactDistance", 6.0, 2.0, 16.0);
        EYE_TICKS = builder.comment("How long the eye contact has to last (20 = one second).")
                .defineInRange("eyeContactTicks", 20, 4, 200);
        builder.pop();

        builder.push("spawning");
        WARRIOR_CHANCE = builder.comment("Share of natural Piglins that become duelling warriors.")
                .defineInRange("piglinWarrior", 0.12, 0, 1);
        PIGLIN_ELDER_CHANCE = builder.defineInRange("piglinElder", 0.04, 0, 1);
        CAPTIVE_CHANCE = builder.comment("Share of natural Piglins that are found tied up.")
                .defineInRange("captivePiglin", 0.02, 0, 1);
        ENDER_ELDER_CHANCE = builder.comment("Share of the natural spawn attempts of Enderman Elders that succeed.")
                .defineInRange("endermanElder", 0.35, 0, 1);
        ENDER_ELDER_SPACING = builder.comment("No Elder appears within this distance of another one.")
                .defineInRange("endermanElderSpacing", 160, 0, 1000);
        builder.pop();

        builder.push("dialogue");
        GENDER_DIALOGUE = builder.define("genderLines", true);
        MEMORY_DIALOGUE = builder.define("memoryLines", true);
        RELATION_DIALOGUE = builder.comment("Remarks about your standing with the other civilization.")
                .define("relationLines", true);
        builder.pop();
        SPEC = builder.build();
    }

    private CommonConfig() {
    }

    public static boolean isEnabled(Profession profession) {
        return !DISABLED_PROFESSIONS.get().contains(profession.id().getPath())
                && !DISABLED_PROFESSIONS.get().contains(profession.id().toString());
    }
}
