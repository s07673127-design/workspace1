package com.netherweather.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Per-player presentation ({@code config/netherweather-client.toml}). */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.EnumValue<GraphicsPreset> PRESET;
    public static final ForgeConfigSpec.IntValue PARTICLE_LIMIT;
    public static final ForgeConfigSpec.BooleanValue VOLUMETRIC_FOG;
    public static final ForgeConfigSpec.BooleanValue SURFACE_EFFECTS;
    public static final ForgeConfigSpec.DoubleValue FOG_DENSITY;
    public static final ForgeConfigSpec.BooleanValue REDUCE_FLASHES;
    public static final ForgeConfigSpec.DoubleValue SOUND_VOLUME;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("graphics");
        PRESET = builder.comment("LOW: particles and fog only, no shaders. MEDIUM, HIGH, ULTRA: volumetric weather and",
                        "terrain effects in rising quality. In game: /netherweathergraphics <preset>")
                .defineEnum("preset", GraphicsPreset.HIGH);
        PARTICLE_LIMIT = builder.comment("Most particles alive at once, 0 = decided by the preset.",
                        "Vanilla's Particles option is applied on top.")
                .defineInRange("particleLimit", 0, 0, 20000);
        VOLUMETRIC_FOG = builder.comment("Volumetric weather. Has no effect with the LOW preset.")
                .define("volumetricFog", true);
        SURFACE_EFFECTS = builder.comment("Deposits, storm darkness and flash light on the terrain. Not with LOW.")
                .define("surfaceEffects", true);
        FOG_DENSITY = builder.comment("Multiplier for the thickness of weather fog.")
                .defineInRange("fogDensity", 1.0, 0.0, 2.0);
        REDUCE_FLASHES = builder.comment("Photosensitivity option: replaces storm flashes with a faint, slow glow.")
                .define("reduceFlashes", false);
        builder.pop();
        builder.push("sound");
        SOUND_VOLUME = builder.comment("Volume of all weather sounds.").defineInRange("soundVolume", 1.0, 0.0, 1.0);
        builder.pop();
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
