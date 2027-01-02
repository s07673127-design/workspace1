package com.mcatogether;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A whole outfit for a villager, folded. */
public final class OutfitItem extends Item {
    private static final String CLOTHES = "Clothes";

    OutfitItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(String clothes) {
        ItemStack stack = new ItemStack(Shop.OUTFIT.get());
        stack.getOrCreateTag().putString(CLOTHES, clothes);
        return stack;
    }

    public static String clothes(ItemStack stack) {
        return stack.getTag() == null ? "" : stack.getTag().getString(CLOTHES);
    }

    @Override
    public Component getName(ItemStack stack) {
        String clothes = clothes(stack);
        if (clothes.isEmpty()) {
            return super.getName(stack);
        }
        return Component.translatable("item.mcatogether.outfit.of", Component.translatable("outfit.mcatogether." + Outfits.kind(clothes)),
                Component.translatable("outfit.mcatogether." + (Outfits.isFor(clothes, true) ? Outfits.isFor(clothes, false) ? "both" : "woman" : "man")));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.mcatogether.outfit.hint").withStyle(ChatFormatting.GRAY));
    }
}
