package com.civilizations.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * @param maleWeight   relative frequency among males, 0 for professions that are only given on purpose
 * @param femaleWeight relative frequency among females
 * @param important    individuals of this profession keep lasting memories of players and carry a visible name
 */
public record Profession(ResourceLocation id, ResourceLocation civilization, int maleWeight, int femaleWeight,
                         boolean important) {
    public Component displayName() {
        return Component.translatable("profession." + id.getNamespace() + "." + id.getPath());
    }
}
