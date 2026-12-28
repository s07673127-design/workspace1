package com.netherweather.client.particle;

/**
 * Appearance and behaviour of the small and large weather particles.
 * Tiles refer to the 4x4 atlas {@code textures/particle/weather_atlas.png}; the last row holds the clouds.
 */
enum ParticleKind {
    //            tiles, size             life       fall     wind   turb   spin  tumble flick  opacity stretch colour, second colour
    EMBER(new int[]{0}, 0.030F, 0.101F, 60, 130, -0.012F, 1.05F, 1.5F, 0.0F, 0.0F, 0.55F, 0.0F, 1.2F, 0xFF7A1E, 0xFFC050),
    SPARK(new int[]{1}, 0.027F, 0.061F, 22, 55, -0.030F, 1.60F, 2.6F, 0.0F, 0.0F, 0.35F, 0.0F, 4.5F, 0xFFB040, 0xFFE9A0),
    CINDER(new int[]{8}, 0.075F, 0.180F, 70, 150, 0.022F, 0.90F, 1.0F, 0.07F, 0.4F, 0.40F, 0.5F, 0.0F, 0xFF5A14, 0xFF9A3C),
    ASH_FINE(new int[]{2, 3}, 0.045F, 0.120F, 90, 190, 0.030F, 1.00F, 1.0F, 0.06F, 1.0F, 0.0F, 0.85F, 0.0F, 0x4A4341, 0x8C8380),
    ASH_FLAKE(new int[]{2, 3}, 0.120F, 0.285F, 90, 200, 0.045F, 0.95F, 1.2F, 0.09F, 1.0F, 0.0F, 0.92F, 0.0F, 0x262120, 0x6A6260),
    CRIMSON_SPORE(new int[]{4}, 0.045F, 0.150F, 110, 220, 0.018F, 0.90F, 1.2F, 0.03F, 0.0F, 0.15F, 0.35F, 0.0F, 0xD01822, 0xFF5548),
    CRIMSON_CLUSTER(new int[]{5}, 0.150F, 0.360F, 120, 230, 0.022F, 0.85F, 1.4F, 0.04F, 0.5F, 0.10F, 0.70F, 0.0F, 0x8A0E18, 0xE03038),
    WARPED_SPORE(new int[]{4}, 0.045F, 0.158F, 110, 230, 0.002F, 0.80F, 3.0F, 0.04F, 0.0F, 0.45F, 0.10F, 0.0F, 0x14B8A6, 0x7CFFF0),
    WARPED_CLUSTER(new int[]{5}, 0.135F, 0.315F, 120, 230, 0.006F, 0.75F, 3.4F, 0.06F, 0.4F, 0.35F, 0.45F, 0.0F, 0x0E6E86, 0x38E0D0),
    SOUL_SNOW(new int[]{7}, 0.045F, 0.143F, 90, 190, 0.034F, 1.00F, 0.9F, 0.05F, 0.6F, 0.10F, 0.20F, 0.0F, 0x9CCFDC, 0xE6FBFF),
    SOUL_WISP(new int[]{6}, 0.175F, 0.375F, 90, 170, -0.010F, 0.70F, 2.0F, 0.0F, 0.0F, 0.35F, 0.0F, 0.0F, 0x3FD0F0, 0xA8F6FF),
    STREAK(new int[]{9}, 0.022F, 0.048F, 14, 34, 0.0F, 2.20F, 0.5F, 0.0F, 0.0F, 0.0F, 0.0F, 7.0F, 0xFFFFFF, 0xFFFFFF),
    CLOUD(new int[]{12, 13, 14, 15}, 3.500F, 9.000F, 130, 240, 0.004F, 0.80F, 0.3F, 0.006F, 0.0F, 0.0F, 0.75F, 0.0F, 0xFFFFFF, 0xFFFFFF);

    static final ParticleKind[] VALUES = values();

    final int[] tiles;
    final float minSize;
    final float maxSize;
    final int minLife;
    final int maxLife;
    /** Speed of sinking in still air; negative values rise. */
    final float fall;
    final float wind;
    final float turbulence;
    final float spin;
    /** How much the sprite turns its edge towards the viewer while rotating in space. */
    final float tumble;
    final float flicker;
    /** 0 adds pure light, 1 fully covers what is behind. */
    final float opacity;
    /** Length per speed for sprites aligned with their direction of flight; 0 = not aligned. */
    final float stretch;
    final float[] color;
    final float[] accent;

    ParticleKind(int[] tiles, float minSize, float maxSize, int minLife, int maxLife, float fall, float wind,
                 float turbulence, float spin, float tumble, float flicker, float opacity, float stretch,
                 int color, int accent) {
        this.tiles = tiles;
        this.minSize = minSize;
        this.maxSize = maxSize;
        this.minLife = minLife;
        this.maxLife = maxLife;
        this.fall = fall;
        this.wind = wind;
        this.turbulence = turbulence;
        this.spin = spin;
        this.tumble = tumble;
        this.flicker = flicker;
        this.opacity = opacity;
        this.stretch = stretch;
        this.color = unpack(color);
        this.accent = unpack(accent);
    }

    private static float[] unpack(int rgb) {
        return new float[]{(rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F};
    }
}
