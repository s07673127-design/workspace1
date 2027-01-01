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

    /** How far behind the feet the seat of the trousers is, in blocks. */
    public double back() {
        return switch (this) {
            case STANDING -> 0.22;
            case SITTING -> 0.33;
            case SQUATTING -> 0.30;
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
