package com.realisticlife.toilet;

import java.util.Locale;

public enum ToiletPose {
    STANDING,
    SITTING,
    SQUATTING;

    /** How far the whole figure sinks, in blocks. */
    public float drop() {
        return switch (this) {
            case STANDING -> 0.0F;
            // On a low stool, or on the heels with some space below.
            case SITTING -> 0.38F;
            case SQUATTING -> 0.42F;
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
