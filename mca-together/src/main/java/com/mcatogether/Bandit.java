package com.mcatogether;

import net.minecraftforge.fml.ModList;

/** With the mod Bandits every zombie is a bandit, those that were villagers of MCA too. */
public final class Bandit {
    public static final boolean THERE = ModList.get().isLoaded("bandits");

    private Bandit() {
    }
}
