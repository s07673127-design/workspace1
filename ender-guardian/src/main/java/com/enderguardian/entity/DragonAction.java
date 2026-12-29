package com.enderguardian.entity;

/** What her body does right now. The model blends between these. */
public enum DragonAction {
    NONE, ROAR, BITE, REACH, HOLD, GAZE, HEAL, LICK, SHIELD, SLEEP, SIT, EAT, DANCE,
    /** Somebody is in her front limbs, sits on her back or sleeps under her wing. */
    PLAY, PLAY_LICK, RIDE, REST,
    /** A doll that dances from side to side, or flies up and down between her claws. */
    DOLL_SWING, DOLL_TOSS,
    /** Pressed against her chest, both front limbs around the player. */
    HUG,
    /** Held in front of an angry face. */
    SCOLD,
    /** Takes food from a hand; afterwards one of the reactions. */
    FEED, CHEW, GULP, SAVOUR, SPIT, DELIGHT,
    /** Asleep with both front limbs around the player. */
    CUDDLE;

    /** The player sleeps too, under her wing or in her front limbs. */
    public boolean isNap() {
        return this == REST || this == CUDDLE;
    }

    public boolean isTasting() {
        return ordinal() >= FEED.ordinal() && ordinal() <= DELIGHT.ordinal();
    }

    /** Somebody is held up in front of her while she sits. */
    public boolean isHolding() {
        return this == PLAY || this == PLAY_LICK || this == DOLL_SWING || this == DOLL_TOSS || this == HUG || this == SCOLD;
    }

    /** She licks somebody, once or three times. */
    public boolean isHealing() {
        return this == HEAL || this == LICK;
    }
}
