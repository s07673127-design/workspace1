package com.civilizations.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Presentation settings of each player ({@code config/civilizations-client.toml}). */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue TEXT_SPEED;
    public static final ForgeConfigSpec.BooleanValue PORTRAITS;
    public static final ForgeConfigSpec.BooleanValue CITIZEN_LOOKS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        TEXT_SPEED = builder.comment("Characters per tick in dialogues, 0 shows the text at once.")
                .defineInRange("dialogueTextSpeed", 3, 0, 100);
        PORTRAITS = builder.comment("Shows the citizen in dialogues.").define("dialoguePortraits", true);
        CITIZEN_LOOKS = builder.comment("Draws gender and profession details on Piglins and Endermen.")
                .define("citizenLooks", true);
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
