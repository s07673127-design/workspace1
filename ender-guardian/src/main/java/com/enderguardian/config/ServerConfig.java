package com.enderguardian.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Rules of the world. */
public final class ServerConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue TRUST_FACTOR;
    public static final ForgeConfigSpec.BooleanValue OPEN_THE_WAY;
    public static final ForgeConfigSpec.BooleanValue VOID_RESCUE;
    public static final ForgeConfigSpec.IntValue RESCUE_COOLDOWN;
    public static final ForgeConfigSpec.IntValue HEAL_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue HEAL_AMOUNT;
    public static final ForgeConfigSpec.DoubleValue BITE_DAMAGE;
    public static final ForgeConfigSpec.IntValue SHIELD_COOLDOWN;
    public static final ForgeConfigSpec.IntValue IDLE_TALK;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        TRUST_FACTOR = builder.comment("Multiplies all trust that is gained.").defineInRange("trustFactor", 1.0, 0.1, 10.0);
        OPEN_THE_WAY = builder.comment("After peace the dragon opens the exit portal and the first gateway, so that players can",
                "leave the End and reach the outer islands without killing her.").define("openTheWay", true);
        VOID_RESCUE = builder.comment("At the highest trust the dragon catches players who fall into the void.").define("voidRescue", true);
        RESCUE_COOLDOWN = builder.comment("Seconds until she can catch the same player again.").defineInRange("rescueCooldown", 300, 0, 86400);
        HEAL_COOLDOWN = builder.comment("Seconds until she heals the same player again by herself. Whoever asks her never has to wait.").defineInRange("healPause", 8, 0, 86400);
        HEAL_AMOUNT = builder.comment("Health points she restores (2 = one heart).").defineInRange("healAmount", 10.0, 1.0, 100.0);
        BITE_DAMAGE = builder.comment("Damage of her bite when she protects a player.").defineInRange("biteDamage", 12.0, 0.0, 200.0);
        SHIELD_COOLDOWN = builder.comment("Seconds until she can shield the same player with her wings again.")
                .defineInRange("shieldCooldown", 60, 0, 86400);
        IDLE_TALK = builder.comment("Average number of seconds between remarks she makes on her own. 0 turns them off.")
                .defineInRange("idleTalk", 240, 0, 86400);
        SPEC = builder.build();
    }

    private ServerConfig() {
    }
}
