package com.realisticlife.toilet;

import java.util.Locale;

public enum ToiletPose {
    STANDING,
    SITTING,
    SQUATTING;

    /** How far the whole figure sinks, in blocks. */
    public float drop(ToiletNeed need) {
        return switch (this) {
            case STANDING -> 0.0F;
            // On the ground, or on the heels with some space below.
            case SITTING -> need == ToiletNeed.URINATION ? 0.58F : 0.36F;
            case SQUATTING -> 0.34F;
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
