package com.civilizations.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

/**
 * A civilization with its own, completely independent reputation.
 *
 * @param id                 also the name of its GUI texture and the prefix of its translations
 * @param color              accent colour of the interface
 * @param levelStarts        lowest reputation of every level, ascending and starting with 0
 * @param members            which entities belong to it
 * @param enabled            read whenever the civilization is about to do something
 * @param startingReputation reputation of a player who was never met
 */
public record Civilization(ResourceLocation id, int color, List<Integer> levelStarts, Predicate<Entity> members,
                           BooleanSupplier enabled, DoubleSupplier startingReputation) {
    public static final int MAX_REPUTATION = 100;

    public int level(double reputation) {
        int level = 0;
        while (level + 1 < levelStarts.size() && reputation >= levelStarts.get(level + 1)) {
            level++;
        }
        return level;
    }

    public int levelStart(int level) {
        return levelStarts.get(Mth.clamp(level, 0, levelStarts.size() - 1));
    }

    public String key() {
        return id.getNamespace() + "." + id.getPath();
    }

    public Component displayName() {
        return Component.translatable("civilization." + key());
    }

    public Component levelName(int level) {
        return Component.translatable("level." + key() + "." + level);
    }
}
