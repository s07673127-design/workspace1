package com.wildcrownpeoples;

import java.util.Locale;

/** The three peoples of this mod. */
public enum People {
    RAIDER(10), SAMURAI(8), ELF(8);

    /** Number of looks of ordinary members; look 0 belongs to the leader. */
    public final int looks;

    People(int looks) {
        this.looks = looks;
    }

    public String id() {
        return switch (this) {
            case RAIDER -> "desert_raider";
            case SAMURAI -> "samurai";
            case ELF -> "elf";
        };
    }

    public boolean takesToll() {
        return this != ELF;
    }

    @Override
    public String toString() {
        return name().toLowerCase(Locale.ROOT);
    }
}
