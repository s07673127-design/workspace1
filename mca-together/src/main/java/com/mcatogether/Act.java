package com.mcatogether;

import java.util.Locale;

/** Everything that two can do together. Those at the end cannot be chosen. */
public enum Act {
    HOLD_HANDS(Who.PARTNER, 0, 0),
    SLEEP_HUG(Who.PARTNER, 0, 0),
    LIE_HUG(Who.PARTNER, 0, 0),
    LIFT(Who.PARTNER, 110, 0),
    SLOW_DANCE(Who.PARTNER, 400, 0),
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
    HUG(Who.PARTNER, 120, 0),
    HAND_KISS(Who.PARTNER, 80, 0),
    FLOWERS(Who.PARTNER, 90, 0),
    SERENADE(Who.PARTNER, 240, 0),
    TWIRL(Who.PARTNER, 90, 0),
    SHOULDER_REST(Who.PARTNER, 0, 0),
    HEART_HANDS(Who.PARTNER, 90, 0),
    SWEET_WORDS(Who.PARTNER, 90, 0),
    RATE_OUTFIT(Who.PARTNER, 100, 0),
    FIX_HAIR(Who.PARTNER, 160, 0),
    BED_HANDS(Who.PARTNER, 0, 0),
    BED_SHOULDER(Who.PARTNER, 0, 0),
    BED_TALK(Who.PARTNER, 0, 0),
    BED_BACK_HUG(Who.PARTNER, 0, 0),
    BED_CUDDLE(Who.PARTNER, 0, 0),
    BED_READ(Who.PARTNER, 0, 0),
    BATH_RELAX(Who.PARTNER, 0, 0),
    BATH_SHOULDER(Who.PARTNER, 0, 0),
    BATH_HAIR(Who.PARTNER, 0, 0),
    BATH_SPLASH(Who.PARTNER, 0, 0),
    PICNIC(Who.PARTNER, 300, 0),
    CAMPFIRE(Who.PARTNER, 0, 0),
    UMBRELLA(Who.PARTNER, 0, 0),
    DINNER(Who.PARTNER, 320, 0),
    FEED_CAKE(Who.PARTNER, 160, 0),
    LOVE_LETTER(Who.PARTNER, 110, 0),
    RAIN_DANCE(Who.PARTNER, 300, 0),
    HIGH_FIVE(Who.FRIEND, 50, 0),
    FIST_BUMP(Who.FRIEND, 50, 5),
    JOKE(Who.FRIEND, 110, 5),
    HANDSHAKE(Who.BEST, 120, 50),
    ARM_IN_ARM(Who.BEST, 200, 50),
    HAGGLE(Who.VILLAGE, 110, 0),
    NEIGHBOUR(Who.VILLAGE, 110, 0),
    TABLE_MEAL(Who.FRIEND, 400, 5),
    TABLE_DINNER(Who.PARTNER, 520, 0),
    FAMILY(Who.ALONE, 200, 0),
    TRY_ON(Who.ALONE, 242, 0),
    EAT(Who.ALONE, 80, 0),
    PEE(Who.ALONE, 600, 0),
    POOP(Who.ALONE, 600, 0),
    COOK(Who.ALONE, 266, 0),
    DINE(Who.ALONE, 270, 0);

    public enum Who { PARTNER, FRIEND, BEST, VILLAGE, ALONE }

    public static final int TOGETHER = 48;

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
        return walks() || this == TAG || this == SNOWBALLS || this == HELP || this == MUSIC;
    }

    /** What an NPC does alone, but can be sent to. */
    public boolean toilet() {
        return this == PEE || this == POOP;
    }

    public boolean lies() {
        return inBed() || this == STARGAZE;
    }

    /** Side by side, wherever the player goes. */
    public boolean walks() {
        return this == HOLD_HANDS || this == UMBRELLA;
    }

    /** Has general lines for the chat; the others speak in their own way. */
    public boolean talks() {
        return who != Who.ALONE && switch (this) {
            case TAG, FLOWERS, SERENADE, SWEET_WORDS, RATE_OUTFIT, FIX_HAIR, BED_TALK, BED_READ, DINNER, FEED_CAKE, LOVE_LETTER, JOKE, HAGGLE, NEIGHBOUR, TABLE_MEAL, TABLE_DINNER -> false;
            default -> true;
        };
    }

    /** Too much for somebody who is expecting a child. */
    public boolean wild() {
        return this == LIFT || this == TAG || this == SNOWBALLS || this == HELP || this == RAIN_DANCE || this == TWIRL;
    }

    /** In the tub, both in swimwear. */
    public boolean bath() {
        return this == BATH_RELAX || this == BATH_SHOULDER || this == BATH_HAIR || this == BATH_SPLASH;
    }

    /** On chairs at a table. */
    public boolean atTable() {
        return this == DINE || invites();
    }

    /** For this the NPC is invited, and cooks first. */
    public boolean invites() {
        return this == TABLE_MEAL || this == TABLE_DINNER;
    }

    /** What the player has in the hand belongs to it: food, a drink, flowers, an instrument. */
    public boolean needsItem() {
        return moves() || this == MEAL || this == PICNIC || this == DINNER || this == TOAST || this == FEED_CAKE || this == FLOWERS
                || this == SERENADE || this == LOVE_LETTER || this == HAGGLE;
    }

    public boolean inBed() {
        return this == SLEEP_HUG || this == LIE_HUG || this == BED_HANDS || this == BED_SHOULDER || this == BED_TALK
                || this == BED_BACK_HUG || this == BED_CUDDLE || this == BED_READ;
    }

    /** Sits, on the ground or on a chair. The masseur stands. */
    public boolean sits(boolean npc) {
        return this == BACK_TO_BACK || this == MEAL || this == PICNIC || this == DINNER || this == CAMPFIRE || this == SHOULDER_REST || this == MASSAGE && npc || atTable()
                || bath() && !(this == BATH_HAIR && npc);
    }
}
