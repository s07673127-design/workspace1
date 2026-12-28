package com.civilizations.citizen;

import java.util.Locale;

/** The few events that are worth remembering, both by single important citizens and by their whole civilization. */
public enum Memory {
    RELEASED_WARRIOR(true),
    EXECUTED_WARRIOR(false),
    FREED_CAPTIVE(true),
    COMPLETED_QUEST(true),
    TRADED(true),
    ATTACKED(false),
    KILLED(false),
    STOLE(false);

    private final boolean good;

    Memory(boolean good) {
        this.good = good;
    }

    public boolean isGood() {
        return good;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
