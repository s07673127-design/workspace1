package com.enderguardian.entity;

/** What her body does right now. The model blends between these. */
public enum DragonAction {
    NONE, ROAR, BITE, REACH, HOLD, GAZE, HEAL, LICK, SHIELD, SLEEP;

    /** She licks somebody, once or three times. */
    public boolean isHealing() {
        return this == HEAL || this == LICK;
    }
}
