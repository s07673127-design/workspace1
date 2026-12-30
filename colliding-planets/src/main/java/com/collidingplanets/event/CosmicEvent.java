package com.collidingplanets.event;

import java.util.Locale;
import java.util.Optional;

import static com.collidingplanets.event.Rarity.COMMON;
import static com.collidingplanets.event.Rarity.EXTREMELY_RARE;
import static com.collidingplanets.event.Rarity.RARE;
import static com.collidingplanets.event.Rarity.UNCOMMON;

/** The events of the sky with their default settings. */
public enum CosmicEvent {
    PASSING_COMETS(COMMON, Family.COMET, When.NIGHT, 60, 150, 1, 0.0),
    SHOOTING_STARS(COMMON, Family.METEOR, When.NIGHT, 60, 160, 1, 0.0),
    METEOR_SHOWER(COMMON, Family.METEOR, When.NIGHT, 70, 180, 2, 0.5),
    SOLAR_WIND(COMMON, Family.SKY, When.NIGHT, 90, 200, 3, 0.5),
    AURORA_STORM(COMMON, Family.SKY, When.NIGHT, 90, 220, 5, 1.0),
    PLANETARY_GLARE(COMMON, Family.PLANETS, When.ANY, 60, 150, 21, 1.0),
    COSMIC_DUST(COMMON, Family.DUST, When.ANY, 80, 200, 1, 0.5),
    LUNAR_ECLIPSE(UNCOMMON, Family.MOON, When.MIDNIGHT, 120, 180, 4, 0.0),
    SOLAR_ECLIPSE(UNCOMMON, Family.SUN, When.NOON, 120, 180, 6, 0.5),
    PLANETARY_ALIGNMENT(UNCOMMON, Family.PLANETS, When.EVENING, 150, 240, 15, 0.5),
    MASSIVE_COMET(UNCOMMON, Family.COMET, When.NIGHT, 120, 220, 10, 0.5),
    METEOR_FIREBALL(UNCOMMON, Family.METEOR, When.ANY, 20, 30, 3, 0.5),
    RADIATION_WAVES(UNCOMMON, Family.WARP, When.ANY, 70, 150, 25, 1.5),
    ATMOSPHERIC_DISTORTION(UNCOMMON, Family.WARP, When.ANY, 70, 150, 20, 1.5),
    DOUBLE_METEOR_SHOWER(RARE, Family.METEOR, When.NIGHT, 100, 200, 12, 1.0),
    BLOOD_SKY(RARE, Family.SKY, When.ANY, 120, 240, 30, 2.0),
    GRAVITATIONAL_LENS(RARE, Family.WARP, When.NIGHT, 100, 200, 35, 1.5),
    GIANT_SOLAR_FLARE(RARE, Family.PLANETS, When.ANY, 80, 140, 40, 2.0),
    PLANETARY_FRAGMENTATION(EXTREMELY_RARE, Family.PLANETS, When.ANY, 150, 300, 55, 3.0),
    COSMIC_SUPERSTORM(EXTREMELY_RARE, Family.STORM, When.NIGHT, 180, 300, 45, 3.0),
    /** The moon stays close for five Minecraft days: 6000 seconds. */
    CLOSE_MOON(EXTREMELY_RARE, Family.CLOSE_MOON, When.ANY, 6000, 6000, 8, 1.0),
    /** A giant star swells, explodes and leaves a nebula with a pulsar. */
    SUPERNOVA(EXTREMELY_RARE, Family.GRAND, When.EARLY_NIGHT, 200, 260, 20, 1.0),
    /** Two spiral galaxies pass through each other and become one. */
    GALAXY_COLLISION(EXTREMELY_RARE, Family.GRAND, When.EARLY_NIGHT, 220, 280, 12, 1.0),
    /** A giant asteroid hits the moon. Its pieces form a ring, and in the end the moon is whole again. */
    MOON_IMPACT(EXTREMELY_RARE, Family.GRAND, When.MIDNIGHT, 180, 220, 30, 1.0),
    /** Two suns circle around each other, faster and faster, until they burst into an hourglass of gas. */
    STAR_COLLISION(EXTREMELY_RARE, Family.GRAND, When.EARLY_NIGHT, 200, 260, 25, 1.0),
    /** A ringed giant without a sun passes so close that it covers a third of the sky. */
    ROGUE_GIANT(EXTREMELY_RARE, Family.GRAND, When.EARLY_NIGHT, 200, 260, 35, 1.0),
    /** A river of asteroids crosses the sky, and the largest of them break each other. */
    ASTEROID_STORM(EXTREMELY_RARE, Family.GRAND, When.EARLY_NIGHT, 180, 240, 18, 1.0);

    /** Events of the same family would cover each other and are never in the sky together. */
    public enum Family {
        COMET, METEOR, SKY, DUST, MOON, SUN, PLANETS, WARP, STORM, GRAND, CLOSE_MOON
    }

    /** The hours in which an event may begin, in ticks of the day. */
    public enum When {
        ANY(0, 24000), NIGHT(13000, 21500), MIDNIGHT(14500, 18500), NOON(2500, 7500), EVENING(13500, 19000), EARLY_NIGHT(13300, 17500);

        private final int from;
        private final int to;

        When(int from, int to) {
            this.from = from;
            this.to = to;
        }

        public boolean fits(long timeOfDay) {
            return timeOfDay >= from && timeOfDay < to;
        }
    }

    private final Rarity rarity;
    private final Family family;
    private final When when;
    private final int minSeconds;
    private final int maxSeconds;
    private final int unlockDay;
    private final double growth;

    CosmicEvent(Rarity rarity, Family family, When when, int minSeconds, int maxSeconds, int unlockDay, double growth) {
        this.rarity = rarity;
        this.family = family;
        this.when = when;
        this.minSeconds = minSeconds;
        this.maxSeconds = maxSeconds;
        this.unlockDay = unlockDay;
        this.growth = growth;
    }

    /** Whether both may be in the sky at the same time. */
    public boolean goesWith(CosmicEvent other) {
        if (this == other || family == other.family) {
            return false;
        }
        if (this == MOON_IMPACT || other == MOON_IMPACT) {
            return false;
        }
        if (family == Family.CLOSE_MOON || other.family == Family.CLOSE_MOON) {
            return true;
        }
        if (family == Family.STORM || other.family == Family.STORM || isGrand() || other.isGrand()) {
            return false;
        }
        // Eclipses need a quiet sky.
        boolean eclipse = isEclipse() || other.isEclipse();
        return !eclipse || family == Family.DUST || other.family == Family.DUST;
    }

    /** A great event with several acts, which has the sky for itself. */
    public boolean isGrand() {
        return family == Family.GRAND;
    }

    public boolean isEclipse() {
        return family == Family.MOON || family == Family.SUN;
    }

    /** Needs both planets in the sky, so it ends with the collision. */
    public boolean needsPlanets() {
        return family == Family.PLANETS && this != PLANETARY_ALIGNMENT || this == GRAVITATIONAL_LENS;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<CosmicEvent> byId(String id) {
        for (CosmicEvent e : values()) {
            if (e.id().equals(id)) {
                return Optional.of(e);
            }
        }
        return Optional.empty();
    }

    public Rarity rarity() {
        return rarity;
    }

    public When when() {
        return when;
    }

    public double weight() {
        // Often enough to be seen about once in a hundred days.
        return isGrand() ? 7.0 : rarity.weight();
    }

    public double cooldownDays() {
        return this == CLOSE_MOON ? 30.0 : rarity.cooldownDays();
    }

    public int minSeconds() {
        return minSeconds;
    }

    public int maxSeconds() {
        return maxSeconds;
    }

    public int unlockDay() {
        return unlockDay;
    }

    /** How much more likely the event has become on the last day: 1.0 means twice as likely. */
    public double growth() {
        return growth;
    }
}
