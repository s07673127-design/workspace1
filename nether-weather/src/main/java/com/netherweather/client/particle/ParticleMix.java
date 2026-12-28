package com.netherweather.client.particle;

import com.netherweather.weather.WeatherZone;

import static com.netherweather.client.particle.ParticleKind.*;

/** Which particles make up the weather of each zone, in light weather and in a storm. */
enum ParticleMix {
    EMBER_MIX(new ParticleKind[]{EMBER, SPARK, ASH_FINE, CINDER, STREAK},
            new float[]{0.50F, 0.06F, 0.42F, 0.02F, 0.0F}, new float[]{0.60F, 0.18F, 0.13F, 0.07F, 0.02F}),
    CRIMSON_MIX(new ParticleKind[]{CRIMSON_SPORE, CRIMSON_CLUSTER, STREAK},
            new float[]{0.88F, 0.12F, 0.0F}, new float[]{0.74F, 0.25F, 0.01F}),
    WARPED_MIX(new ParticleKind[]{WARPED_SPORE, WARPED_CLUSTER, STREAK},
            new float[]{0.90F, 0.10F, 0.0F}, new float[]{0.78F, 0.21F, 0.01F}),
    SOUL_MIX(new ParticleKind[]{SOUL_SNOW, SOUL_WISP, STREAK},
            new float[]{0.92F, 0.08F, 0.0F}, new float[]{0.93F, 0.03F, 0.04F}),
    ASH_MIX(new ParticleKind[]{ASH_FINE, ASH_FLAKE, CINDER, EMBER, STREAK},
            new float[]{0.70F, 0.26F, 0.03F, 0.01F, 0.0F}, new float[]{0.50F, 0.38F, 0.05F, 0.05F, 0.02F});

    private static final ParticleMix[] VALUES = values();

    private final ParticleKind[] kinds;
    private final float[] light;
    private final float[] storm;

    ParticleMix(ParticleKind[] kinds, float[] light, float[] storm) {
        this.kinds = kinds;
        this.light = light;
        this.storm = storm;
    }

    static ParticleMix of(int zone) {
        return VALUES[WeatherZone.byIndex(zone).ordinal()];
    }

    /** @param roll in [0, 1); both weight lists add up to 1 */
    ParticleKind pick(float storminess, float roll) {
        for (int i = 0; i < kinds.length; i++) {
            roll -= light[i] + (storm[i] - light[i]) * storminess;
            if (roll < 0.0F) {
                return kinds[i];
            }
        }
        return kinds[0];
    }
}
