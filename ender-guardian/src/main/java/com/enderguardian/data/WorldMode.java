package com.enderguardian.data;

/** What the world and the dragon are to each other. */
public enum WorldMode {
    /** She is alive and nobody has answered her question yet. */
    UNDECIDED,
    PEACE,
    /** The vanilla boss fight. */
    WAR,
    /** She was killed. The vanilla ritual with four crystals brings her back. */
    SLAIN;

    /** She is present as a character and the vanilla fight rests. */
    public boolean isCalm() {
        return this == UNDECIDED || this == PEACE;
    }
}
