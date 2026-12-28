package com.enderguardian.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue SUBTITLES;
    public static final ForgeConfigSpec.BooleanValue RESCUE_CAMERA;
    public static final ForgeConfigSpec.BooleanValue TURN_VIEW;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        SUBTITLES = builder.comment("Shows what the dragon says as text.").define("subtitles", true);
        RESCUE_CAMERA = builder.comment("Shows a rescue from the void from outside.").define("rescueCamera", true);
        TURN_VIEW = builder.comment("Turns the view to the dragon when a conversation starts.").define("turnViewInDialogue", true);
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
