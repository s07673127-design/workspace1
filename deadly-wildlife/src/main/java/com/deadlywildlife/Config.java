package com.deadlywildlife;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue SPAWN_CHANCE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DISABLED;
    public static final ForgeConfigSpec.DoubleValue DAMAGE;
    public static final ForgeConfigSpec.DoubleValue VENOM_TIME;
    public static final ForgeConfigSpec.BooleanValue VENOM_KILLS;
    public static final ForgeConfigSpec.BooleanValue HUNTING;
    public static final ForgeConfigSpec.BooleanValue STEALING;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        SPAWN_CHANCE = builder.comment("Share of the natural spawn attempts that succeed. 0 = no animal appears by itself.").defineInRange("spawning.chance", 0.35, 0, 1);
        DISABLED = builder.comment("Animals that never appear by themselves, for example [\"killer_bee\", \"black_widow\"].")
                .defineListAllowEmpty("spawning.disabled", List.of(), value -> value instanceof String);
        DAMAGE = builder.comment("Multiplies the damage of bites, stings and blows.").defineInRange("danger.damage", 1.0, 0, 10);
        VENOM_TIME = builder.comment("Multiplies how long venom works. 0 = no venom.").defineInRange("danger.venomTime", 1.0, 0, 10);
        VENOM_KILLS = builder.comment("Whether venom can kill. If not, it stops at half a heart.").define("danger.venomKills", true);
        HUNTING = builder.comment("Whether predators hunt animals.").define("behaviour.hunting", true);
        STEALING = builder.comment("Whether baboons steal food from players.").define("behaviour.stealing", true);
        SPEC = builder.build();
    }

    private Config() {
    }
}
