package com.collidingplanets.sky;

/** The acts of the great events as parts of their length. The shader grand.fsh uses the same moments. */
public final class GrandMoments {
    /** The giant star explodes. */
    public static final double SUPERNOVA = 0.38;
    /** The galaxies pass through each other for the first time and become one. */
    public static final double GALAXIES_MEET = 0.42;
    public static final double GALAXIES_MERGE = 0.72;
    /** The asteroid hits the moon. */
    public static final double MOON_HIT = 0.34;

    /** Two stars touch and burst. */
    public static final double STARS_CRASH = 0.50;
    /** Collisions of two giants within one storm of asteroids. */
    public static final int ASTEROID_HITS = 7;

    private GrandMoments() {
    }

    public static double asteroidHit(int index) {
        return 0.13 + 0.115 * index + 0.03 * Math.sin(index * 2.4);
    }

    /** A short flash of the whole sky. */
    public static double flash(double moment, double fall, double t) {
        return Smooth.step(moment - 0.004, moment + 0.002, t) * (1.0 - Smooth.step(moment + 0.006, moment + fall, t));
    }

    /** The light of the exploded star on sky and land: sudden, then slowly weaker. */
    public static double afterglow(double moment, double t) {
        return t < moment ? 0.0 : Math.exp(-(t - moment) * 5.0);
    }
}
