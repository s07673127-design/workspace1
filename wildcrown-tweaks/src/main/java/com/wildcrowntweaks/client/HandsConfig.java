package com.wildcrowntweaks.client;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/wildcrowntweaks-client.toml: 3D items, and how items lie in the hand together with Hold My Items. The game reads changes while it runs. */
public final class HandsConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.BooleanValue SHAPE;
    public static final ForgeConfigSpec.DoubleValue TURN;
    public static final ForgeConfigSpec.DoubleValue SIZE;
    public static final ForgeConfigSpec.DoubleValue SHIELD_DOWN;
    public static final ForgeConfigSpec.DoubleValue SHIELD_SIZE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("hands");
        ENABLED = builder.comment("Items in the first person show their face instead of their edge, and shields cover less of the screen.").define("enabled", true);
        SHAPE = builder.comment("Flat items of the game and of all mods look as in the inventory, one pixel thick, with straight edges instead of steps.").define("shape3d", true);
        TURN = builder.comment("How far flat items turn their face to the player, in degrees.").defineInRange("turn", 25.0, -90.0, 90.0);
        SIZE = builder.comment("Size of flat items in the hand. 1 is the size of Hold My Items.").defineInRange("size", 0.8, 0.3, 1.5);
        SHIELD_DOWN = builder.comment("How much lower a shield is held while it does not block.").defineInRange("shieldDown", 0.15, 0.0, 1.0);
        SHIELD_SIZE = builder.comment("Size of a shield while it does not block.").defineInRange("shieldSize", 0.85, 0.3, 1.0);
        builder.pop();
        SPEC = builder.build();
    }

    private HandsConfig() {}
}
