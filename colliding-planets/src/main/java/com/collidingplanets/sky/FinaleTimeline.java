package com.collidingplanets.sky;

/** The acts of the collision as parts (0 to 1) of its length. Every value here is a brightness or amount from 0 to 1. */
public final class FinaleTimeline {
    /** The surfaces meet. */
    public static final double CONTACT = 0.32;
    /** The explosion of light. */
    public static final double BLAST = 0.44;

    private FinaleTimeline() {
    }

    /** The atmospheres reach into each other. */
    public static double overlap(double t) {
        return Smooth.step(0.08, 0.26, t) * (1.0 - Smooth.step(BLAST, 0.52, t));
    }

    /** The light between the planets. */
    public static double glow(double t) {
        return Smooth.step(0.16, 0.34, t) * (1.0 - Smooth.step(0.50, 0.66, t));
    }

    /** How far the surfaces have molten. */
    public static double melt(double t) {
        return Smooth.step(CONTACT - 0.03, BLAST + 0.04, t);
    }

    /** The bright sky. */
    public static double flash(double t) {
        double rise = Smooth.step(BLAST - 0.03, BLAST + 0.005, t);
        return rise * (1.0 - Smooth.step(BLAST + 0.012, BLAST + 0.060, t));
    }

    /** Seconds do not matter to the waves, only this: 0 at the explosion, 1 when the last wave has left the sky. */
    public static double wave(double t) {
        return Smooth.clamp((t - BLAST) / 0.46);
    }

    /** The planets break up into light. */
    public static double dissolve(double t) {
        return Smooth.step(BLAST + 0.01, 0.66, t);
    }

    public static double debris(double t) {
        return Smooth.step(BLAST, BLAST + 0.03, t) * (1.0 - Smooth.step(0.86, 1.0, t));
    }

    /** Clouds and sky change colour. */
    public static double turmoil(double t) {
        return Smooth.step(0.22, 0.42, t) * (1.0 - 0.8 * Smooth.step(0.78, 1.0, t));
    }

    /** What stays in the sky for ever. */
    public static double remnant(double t) {
        return Smooth.step(0.50, 0.84, t);
    }
}
