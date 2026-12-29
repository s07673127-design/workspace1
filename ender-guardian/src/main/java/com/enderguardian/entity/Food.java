package com.enderguardian.entity;

import com.enderguardian.voice.Emotion;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BowlFoodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SuspiciousStewItem;

import java.util.Locale;
import java.util.Set;

/** What she thinks of food. Anything a player can eat fits somewhere, also food of other mods. */
public enum Food {
    /** Her favorite. */
    CHORUS(DragonAction.DELIGHT, Emotion.EXCITED, 2),
    GOLDEN(DragonAction.DELIGHT, Emotion.EXCITED, 3),
    MEAT(DragonAction.GULP, Emotion.HAPPY, 1),
    FISH(DragonAction.GULP, Emotion.CURIOUS, 1),
    SWEET(DragonAction.SAVOUR, Emotion.HAPPY, 1),
    SOUP(DragonAction.SAVOUR, Emotion.HAPPY, 1),
    PLAIN(DragonAction.CHEW, Emotion.BORED, 0),
    BAD(DragonAction.SPIT, Emotion.ANNOYED, 0);

    private static final Set<Item> SWEETS = Set.of(Items.COOKIE, Items.HONEY_BOTTLE, Items.PUMPKIN_PIE, Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.MELON_SLICE, Items.APPLE);
    private static final Set<Item> GOLD = Set.of(Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_CARROT);

    public final DragonAction reaction;
    public final Emotion mood;
    public final int trust;

    Food(DragonAction reaction, Emotion mood, int trust) {
        this.reaction = reaction;
        this.mood = mood;
        this.trust = trust;
    }

    public String topic() {
        return "food_" + name().toLowerCase(Locale.ROOT);
    }

    public static boolean isFood(ItemStack stack) {
        return stack.is(Items.POPPED_CHORUS_FRUIT) || stack.isEdible();
    }

    public static Food of(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.CHORUS_FRUIT || item == Items.POPPED_CHORUS_FRUIT) {
            return CHORUS;
        } else if (GOLD.contains(item)) {
            return GOLDEN;
        } else if (item instanceof BowlFoodItem || item instanceof SuspiciousStewItem) {
            return SOUP;
        } else if (SWEETS.contains(item)) {
            return SWEET;
        }
        FoodProperties food = stack.getFoodProperties(null);
        // Rotten flesh, spider eyes, pufferfish, poisonous potatoes; raw chicken only sometimes makes somebody sick.
        if (food != null && food.getEffects().stream().anyMatch(effect -> effect.getSecond() > 0.5F
                && effect.getFirst().getEffect().getCategory() == MobEffectCategory.HARMFUL)) {
            return BAD;
        }
        return stack.is(ItemTags.FISHES) ? FISH : food != null && food.isMeat() ? MEAT : PLAIN;
    }

    /** What stays in the hand. */
    public static ItemStack leftover(ItemStack stack) {
        return of(stack) == SOUP ? new ItemStack(Items.BOWL) : stack.getCraftingRemainingItem();
    }
}
