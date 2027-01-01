package com.mcatogether;

import java.util.Locale;

/** Everything that two can do together. The last three are done by an NPC alone. */
public enum Act {
    HOLD_HANDS(Who.PARTNER, 0, 0),
    SLEEP_HUG(Who.PARTNER, 0, 0),
    LIE_HUG(Who.PARTNER, 0, 0),
    LIFT(Who.PARTNER, 110, 0),
    SLOW_DANCE(Who.PARTNER, 400, 0),
    FOREHEAD_KISS(Who.PARTNER, 70, 0),
    MASSAGE(Who.PARTNER, 160, 0),
    STARGAZE(Who.FRIEND, 0, 20),
    MUSIC(Who.FRIEND, 0, 10),
    BACK_TO_BACK(Who.FRIEND, 0, 20),
    ROCK_PAPER_SCISSORS(Who.FRIEND, 90, 0),
    TAG(Who.FRIEND, 900, 5),
    SNOWBALLS(Who.FRIEND, 500, 5),
    TOAST(Who.FRIEND, 90, 10),
    MEAL(Who.FRIEND, 150, 5),
    PINKY_PROMISE(Who.FRIEND, 80, 15),
    HELP(Who.FRIEND, 200, 0),
    EAT(Who.ALONE, 80, 0),
    PEE(Who.ALONE, 600, 0),
    POOP(Who.ALONE, 600, 0);

    public enum Who { PARTNER, FRIEND, ALONE }

    public static final int TOGETHER = 17;

    public final Who who;
    /** Length in ticks; 0 goes on until somebody ends it. */
    public final int ticks;
    /** Hearts that a friend needs. Partners and family need none. */
    public final int hearts;

    Act(Who who, int ticks, int hearts) {
        this.who = who;
        this.ticks = ticks;
        this.hearts = hearts;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Both stay free to walk. */
    public boolean moves() {
        return this == HOLD_HANDS || this == TAG || this == SNOWBALLS || this == HELP || this == MUSIC;
    }

    public boolean lies() {
        return this == SLEEP_HUG || this == LIE_HUG || this == STARGAZE;
    }

    /** Sits on the ground. The masseur stands. */
    public boolean sits(boolean npc) {
        return this == BACK_TO_BACK || this == MEAL || this == MASSAGE && npc;
    }
}
