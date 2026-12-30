package com.collidingplanets.client.render;

import com.collidingplanets.sky.Smooth;

/** The moments of a meteor fireball as parts of the event. */
public final class Fireball {
    static final double ENTER = 0.10;
    static final double BURST = 0.38;
    /** Sound needs some time from up there. */
    public static final double BOOM = 0.50;

    private Fireball() {
    }

    public static float flash(double progress) {
        return (float) (Smooth.step(BURST - 0.05, BURST, progress) * (1.0 - Smooth.step(BURST, BURST + 0.07, progress)));
    }
}
