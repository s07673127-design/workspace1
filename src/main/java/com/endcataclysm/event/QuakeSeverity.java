package com.endcataclysm.event;

import java.util.Locale;

public enum QuakeSeverity {
    MINOR(0.28F, 0.35F, 0.45F),
    MODERATE(0.62F, 0.70F, 0.75F),
    SEVERE(1.0F, 1.0F, 1.0F);

    private static final QuakeSeverity[] VALUES = values();

    private final float shake;
    private final float particles;
    private final float volume;

    QuakeSeverity(float shake, float particles, float volume) {
        this.shake = shake;
        this.particles = particles;
        this.volume = volume;
    }

    public float shake() {
        return shake;
    }

    public float particles() {
        return particles;
    }

    public float volume() {
        return volume;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static QuakeSeverity byOrdinal(int ordinal) {
        return VALUES[Math.max(0, Math.min(VALUES.length - 1, ordinal))];
    }

    /** Picks a severity from non-negative weights; {@code roll} is in [0, 1). All-zero weights yield MINOR. */
    public static QuakeSeverity pick(int minor, int moderate, int severe, double roll) {
        double point = roll * (minor + moderate + severe);
        if (point < minor || minor + moderate + severe == 0) {
            return MINOR;
        }
        return point < minor + moderate ? MODERATE : SEVERE;
    }
}
