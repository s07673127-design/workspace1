package com.civilizations.citizen;

import java.util.Locale;

public enum Gender {
    MALE,
    FEMALE,
    /** Used while gender variants are turned off. */
    NONE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Gender byId(String id) {
        for (Gender gender : values()) {
            if (gender.id().equals(id)) {
                return gender;
            }
        }
        return NONE;
    }
}
