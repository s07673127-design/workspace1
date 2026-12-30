package com.livingvillages.work;

/** What a working villager looks like. Vanilla villagers need it, as their arms are normally folded. */
public enum Pose {
    NONE,
    /** Swings a tool or places blocks. */
    WORK,
    /** Holds a fishing rod out over the water. */
    FISH,
    /** Holds a torch up. */
    TORCH,
    /** Reaches out to a patient. */
    HEAL
}
