package com.collidingplanets.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Every player's own choice: quality, sound and in which dimensions the planets are shown. */
public final class ClientConfig {
    public enum Quality {
        LOW(8), MEDIUM(16), HIGH(28);

        private final int steps;

        Quality(int steps) {
            this.steps = steps;
        }

        /** Layers of an aurora. */
        public int steps() {
            return steps;
        }
    }

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.EnumValue<Quality> QUALITY;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> DIMENSIONS;
    public static final ForgeConfigSpec.BooleanValue LANDSCAPE_LIGHT;
    public static final ForgeConfigSpec.BooleanValue DISTORTION;
    public static final ForgeConfigSpec.BooleanValue FLASHES;
    public static final ForgeConfigSpec.BooleanValue PARTICLES;
    public static final ForgeConfigSpec.DoubleValue VOLUME;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        QUALITY = b.comment("Detail of the auroras and the number of meteors").defineEnum("quality", Quality.MEDIUM);
        DIMENSIONS = b.comment("Dimensions in which the planets are visible. Add modded dimensions that have a sky.")
                .defineList("dimensions", List.of("minecraft:overworld", "minecraft:the_end"), o -> o instanceof String);
        LANDSCAPE_LIGHT = b.comment("The planets, eclipses and coloured skies also tint the light on the landscape.",
                "This only changes the picture: monsters spawn as always.").define("landscapeLight", true);
        DISTORTION = b.comment("Bending of the sky: gravitational lens, warped horizon, radiation waves")
                .define("distortion", true);
        FLASHES = b.comment("Bright flashes of fireballs and of the collision. Also off with the vanilla option",
                "\"Hide Lightning Flashes\".").define("flashes", true);
        PARTICLES = b.comment("Glowing dust in the air around the player").define("dustParticles", true);
        VOLUME = b.comment("Volume of all cosmic sounds. The vanilla slider \"Ambient/Environment\" applies too.")
                .defineInRange("volume", 0.8, 0.0, 1.0);
        SPEC = b.build();
    }

    private ClientConfig() {
    }
}
