package com.enderguardian.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue SUBTITLES;
    public static final ForgeConfigSpec.BooleanValue FIRST_PERSON;
    public static final ForgeConfigSpec.BooleanValue TURN_VIEW;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        SUBTITLES = builder.comment("Shows what the dragon says as text.").define("subtitles", true);
        FIRST_PERSON = builder.comment("Turns the view to the dragon in the first person while she heals or rescues you.").define("firstPersonScenes", true);
        TURN_VIEW = builder.comment("Turns the view to the dragon when a conversation starts.").define("turnViewInDialogue", true);
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
