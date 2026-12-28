package com.realisticlife.toilet;

import java.util.Locale;

public enum ToiletPose {
    STANDING,
    SITTING,
    SQUATTING;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
