package com.enderguardian.minigame;

import java.util.List;
import java.util.random.RandomGenerator;

/** Rules of a game for two. Knows nothing about players or dragons: side 0 begins, side 1 answers. */
public interface Board {
    int NOBODY = -1;

    /** Side whose turn it is. */
    int side();

    /** All allowed moves of that side; empty as soon as the game is over. */
    List<Integer> moves();

    void play(int move);

    boolean isOver();

    /** Side that has won, or {@link #NOBODY}. */
    int winner();

    /** One number for every field from the top left corner, 0 is empty. */
    byte[] cells();

    /** The last move took a piece. */
    default boolean tookPiece() {
        return false;
    }

    /** The king of the side whose turn it is can be taken. */
    default boolean isCheck() {
        return false;
    }

    /** A good, but not a perfect move. Must not be called when the game is over. */
    int think(RandomGenerator random);

    Board copy();
}
