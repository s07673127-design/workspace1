package com.realisticlife.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Presentation settings of each player ({@code config/realisticlife-client.toml}). */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue SHOW_HUD;
    public static final ForgeConfigSpec.IntValue URINATION_X;
    public static final ForgeConfigSpec.IntValue URINATION_Y;
    public static final ForgeConfigSpec.IntValue DEFECATION_X;
    public static final ForgeConfigSpec.IntValue DEFECATION_Y;
    public static final ForgeConfigSpec.BooleanValue TOILET_ANIMATIONS;
    public static final ForgeConfigSpec.BooleanValue TOILET_CAMERA;
    public static final ForgeConfigSpec.BooleanValue FIRST_PERSON;
    public static final ForgeConfigSpec.BooleanValue SHOW_MCA_OUTFIT;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("hud");
        SHOW_HUD = builder.define("showIndicators", true);
        URINATION_X = builder.comment("Offsets in GUI pixels from the place above the vanilla bars on the right.")
                .defineInRange("urinationX", 0, -5000, 5000);
        URINATION_Y = builder.defineInRange("urinationY", 0, -5000, 5000);
        DEFECATION_X = builder.defineInRange("defecationX", 0, -5000, 5000);
        DEFECATION_Y = builder.defineInRange("defecationY", 0, -5000, 5000);
        builder.pop();
        builder.push("toilet");
        TOILET_ANIMATIONS = builder.define("animations", true);
        TOILET_CAMERA = builder.comment("Special camera during a toilet interaction.").define("camera", true);
        FIRST_PERSON = builder.comment("First person with visible body instead of the front camera. The camera key changes this.")
                .define("firstPersonCamera", false);
        builder.pop();
        builder.push("clothing");
        SHOW_MCA_OUTFIT = builder.comment("Also draw the outfit painted by Minecraft Comes Alive below the clothing.")
                .define("showMcaOutfit", false);
        builder.pop();
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
