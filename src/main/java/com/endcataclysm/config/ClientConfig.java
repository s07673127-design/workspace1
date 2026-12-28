package com.endcataclysm.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Per-player presentation settings ({@code config/endcataclysm-client.toml}). */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.DoubleValue PARTICLE_DENSITY;
    public static final ForgeConfigSpec.BooleanValue LOW_PARTICLE_MODE;
    public static final ForgeConfigSpec.DoubleValue CAMERA_SHAKE;
    public static final ForgeConfigSpec.DoubleValue SOUND_VOLUME;
    public static final ForgeConfigSpec.DoubleValue SUPERNOVA_BRIGHTNESS;
    public static final ForgeConfigSpec.DoubleValue TRANSITION_SPEED;
    public static final ForgeConfigSpec.BooleanValue REDUCE_FLASHES;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("performance");
        PARTICLE_DENSITY = builder
                .comment("Particle amount multiplier. Vanilla's own Particles option is applied on top.")
                .defineInRange("particleDensity", 1.0, 0.0, 3.0);
        LOW_PARTICLE_MODE = builder
                .comment("For low-end computers: a quarter of the particles and simplified sky geometry.")
                .define("lowParticleMode", false);
        builder.pop();

        builder.push("effects");
        CAMERA_SHAKE = builder
                .comment("Camera shake multiplier. 0 disables all shaking.")
                .defineInRange("cameraShakeIntensity", 1.0, 0.0, 2.0);
        SUPERNOVA_BRIGHTNESS = builder
                .comment("Brightness multiplier for the supernova's star, glow and flash.")
                .defineInRange("supernovaBrightness", 1.0, 0.0, 2.0);
        TRANSITION_SPEED = builder
                .comment("How fast events fade in and out. 1.0 is about 10 seconds, 2.0 is twice as fast.")
                .defineInRange("weatherTransitionSpeed", 1.0, 0.1, 10.0);
        REDUCE_FLASHES = builder
                .comment("Photosensitivity option: removes lightning flicker and full-screen flashes.")
                .define("reduceFlashes", false);
        builder.pop();

        builder.push("sound");
        SOUND_VOLUME = builder
                .comment("Volume multiplier for all sounds of this mod.")
                .defineInRange("soundVolume", 1.0, 0.0, 1.0);
        builder.pop();

        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
