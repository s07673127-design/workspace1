package com.collidingplanets.event;

/** How special an event is. The number is the default probability compared with other events. */
public enum Rarity {
    COMMON(100.0, 0.4), UNCOMMON(30.0, 2.0), RARE(8.0, 6.0), EXTREMELY_RARE(2.0, 15.0);

    private final double weight;
    private final double cooldownDays;

    Rarity(double weight, double cooldownDays) {
        this.weight = weight;
        this.cooldownDays = cooldownDays;
    }

    public double weight() {
        return weight;
    }

    public double cooldownDays() {
        return cooldownDays;
    }
}
