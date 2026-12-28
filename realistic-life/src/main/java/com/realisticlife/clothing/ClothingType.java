package com.realisticlife.clothing;

import com.realisticlife.life.PlayerLife;

import java.util.Locale;

/** The four clothing slots. The order is the index in the clothing inventory. */
public enum ClothingType {
    SHIRT,
    TROUSERS,
    UNDERWEAR,
    BRA;

    public static final ClothingType[] VALUES = values();

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The bra slot only exists for characters that are adult and female in Minecraft Comes Alive. */
    public boolean isAvailable(PlayerLife life) {
        return this != BRA || life.isFemale() && life.isAdult();
    }
}
