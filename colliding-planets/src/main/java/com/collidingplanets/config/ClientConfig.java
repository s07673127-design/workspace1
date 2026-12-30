package com.collidingplanets.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Every player's own choice: quality, sound and in which dimensions the planets are shown. */
public final class ClientConfig {
    public enum Quality {
        LOW(8, 0.34, 0.40), MEDIUM(16, 0.5, 0.65), HIGH(28, 0.8, 1.0);

        private final int steps;
        private final double light;
        private final double scene;

        Quality(int steps, double light, double scene) {
            this.steps = steps;
            this.light = light;
            this.scene = scene;
        }

        /** Size of the picture for soft light such as auroras and shockwaves. */
        public double light() {
            return light;
        }

        /** Size of the picture for the great events, which have finer details. */
        public double scene() {
            return scene;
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
    public static final ForgeConfigSpec.DoubleValue CAMERA_SHAKE;
    public static final ForgeConfigSpec.DoubleValue VOLUME;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        QUALITY = b.comment("LOW is made for weak graphics cards, MEDIUM looks almost like HIGH and is much faster.",
                "Changes the sharpness of lights and clouds, the detail of planets and auroras, and the number of meteors.")
                .defineEnum("quality", Quality.MEDIUM);
        DIMENSIONS = b.comment("Dimensions in which the planets are visible. Add modded dimensions that have a sky.")
                .defineList("dimensions", List.of("minecraft:overworld", "minecraft:the_end"), o -> o instanceof String);
        LANDSCAPE_LIGHT = b.comment("The planets, eclipses and coloured skies also tint the light on the landscape.",
                "This only changes the picture: monsters spawn as always.").define("landscapeLight", true);
        DISTORTION = b.comment("Bending of the sky: gravitational lens, warped horizon, radiation waves")
                .define("distortion", true);
        FLASHES = b.comment("Bright flashes of fireballs and of the collision. Also off with the vanilla option",
                "\"Hide Lightning Flashes\".").define("flashes", true);
        PARTICLES = b.comment("Glowing dust in the air around the player").define("dustParticles", true);
        CAMERA_SHAKE = b.comment("How strongly the camera shakes during great events. 0 turns it off.",
                "The vanilla option \"Distortion Effects\" weakens it too.").defineInRange("cameraShake", 1.0, 0.0, 3.0);
        VOLUME = b.comment("Volume of all cosmic sounds. The vanilla slider \"Ambient/Environment\" applies too.")
                .defineInRange("volume", 0.8, 0.0, 1.0);
        SPEC = b.build();
    }

    private ClientConfig() {
    }
}
