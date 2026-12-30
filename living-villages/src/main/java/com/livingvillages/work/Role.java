package com.livingvillages.work;

import java.util.List;
import java.util.Locale;

/** What a villager can do for the village, next to their normal profession. */
public enum Role {
    GARDENER("minecraft:farmer"),
    ROAD_WORKER("minecraft:mason", "minecraft:none"),
    BUILDER("minecraft:mason", "minecraft:none"),
    GUARD("mca:guard", "mca:archer", "minecraft:weaponsmith", "minecraft:armorer"),
    FISHERMAN("minecraft:fisherman"),
    HEALER("minecraft:cleric"),
    SMITH("minecraft:toolsmith");

    private final List<String> defaults;

    Role(String... defaults) {
        this.defaults = List.of(defaults);
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public List<String> defaults() {
        return defaults;
    }

    /** Urgent work may use the last free place of a village, so building never keeps a healer or guard away. */
    public boolean urgent() {
        return this == HEALER || this == SMITH || this == GUARD;
    }
}
