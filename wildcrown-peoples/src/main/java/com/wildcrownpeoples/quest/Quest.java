package com.wildcrownpeoples.quest;

/** A wish of the elves. {@code things} names an item or a tag (with #) for the kinds that need one. */
public enum Quest {
    PLANT_SAPLINGS(Kind.PLANT, "#minecraft:saplings", 8, 6),
    PLANT_FLOWERS(Kind.PLANT, "#minecraft:flowers", 10, 4),
    BREED_ANIMALS(Kind.BREED, "", 3, 6),
    GROW_PLANTS(Kind.GROW, "", 12, 5),
    PROTECT_FOREST(Kind.SLAY, "", 6, 8),
    BRING_FLOWERS(Kind.BRING, "#minecraft:flowers", 12, 4),
    BRING_HONEY(Kind.BRING, "minecraft:honey_bottle", 3, 6),
    BRING_MUSHROOMS(Kind.BRING, "#forge:mushrooms", 10, 5),
    BRING_LILIES(Kind.BRING, "minecraft:lily_pad", 6, 5),
    BRING_MOSS(Kind.BRING, "minecraft:moss_block", 8, 6),
    BRING_BERRIES(Kind.BRING, "minecraft:sweet_berries", 16, 4),
    BRING_SAPLINGS(Kind.BRING, "#minecraft:saplings", 10, 5);

    public enum Kind { PLANT, BREED, GROW, SLAY, BRING }

    public final Kind kind;
    public final String things;
    public final int count;
    public final int emeralds;

    Quest(Kind kind, String things, int count, int emeralds) {
        this.kind = kind;
        this.things = things;
        this.count = count;
        this.emeralds = emeralds;
    }

    public String key() {
        return "quest.wildcrownpeoples." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
