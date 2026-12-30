package com.collidingplanets.sky;

/** The 100 days. Day 1 begins with the sunrise before the mod was first loaded. */
public final class Countdown {
    public static final int DAYS = 100;
    public static final int DAY_TICKS = 24000;
    /** The collision begins when it gets dark on day 100. */
    public static final long FINALE_AT = (DAYS - 1L) * DAY_TICKS + 13000L;

    private Countdown() {
    }

    /** The day shown to players, from 1 to 100. */
    public static int day(long elapsed) {
        return (int) Math.min(DAYS, elapsed / DAY_TICKS + 1);
    }

    /** The same as a number with a fraction: 1.0 is the first sunrise, 100.0 the sunrise of the last day. */
    public static double exactDay(double elapsed) {
        return elapsed / DAY_TICKS + 1.0;
    }

    /**
     * Ticks by which the countdown moves on when the time of day went from one value to another. Sleeping skips ahead,
     * and a clock that was set back ("/time set day") counts as the next time that hour comes.
     */
    public static long advance(long before, long now) {
        long difference = now - before;
        return difference >= 0 ? difference : Math.floorMod(difference, (long) DAY_TICKS);
    }
}
