package com.netherweather.config;

/**
 * @see ClientConfig#PRESET
 */
public enum GraphicsPreset {
    LOW(1500, 45, 18.0F, 0, 0.0F, false),
    MEDIUM(3500, 40, 22.0F, 10, 0.4F, true),
    HIGH(7000, 55, 26.0F, 18, 0.5F, true),
    ULTRA(14000, 80, 32.0F, 30, 0.75F, true);

    private final int particles;
    private final int clouds;
    private final float radius;
    private final int fogSteps;
    private final float fogScale;
    private final boolean surface;

    GraphicsPreset(int particles, int clouds, float radius, int fogSteps, float fogScale, boolean surface) {
        this.particles = particles;
        this.clouds = clouds;
        this.radius = radius;
        this.fogSteps = fogSteps;
        this.fogScale = fogScale;
        this.surface = surface;
    }

    /** Most small particles alive at once. */
    public int particles() {
        return particles;
    }

    /** Most large cloud sprites alive at once. */
    public int clouds() {
        return clouds;
    }

    /** Distance around the camera in which small particles exist. */
    public float radius() {
        return radius;
    }

    /** Samples per pixel of the volumetric pass; 0 turns it off. */
    public int fogSteps() {
        return fogSteps;
    }

    /** Resolution of the volumetric pass relative to the window. */
    public float fogScale() {
        return fogScale;
    }

    /** Whether deposits, storm darkness and flashes are drawn onto the terrain. */
    public boolean surface() {
        return surface;
    }
}
