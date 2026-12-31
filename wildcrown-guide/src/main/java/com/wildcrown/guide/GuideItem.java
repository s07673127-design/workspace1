package com.wildcrown.guide;

import com.wildcrown.guide.client.GuideScreen;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

public final class GuideItem extends Item {
    private final String book;

    /** @param book what the names of its text files start with, "" for the main guide */
    public GuideItem(Properties properties, String book) {
        super(properties);
        this.book = book;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            Client.open(book, hand, null);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        ResourceLocation type = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
        if (!book.isEmpty() || type == null || !type.getNamespace().equals("alexsmobs")) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide) {
            Client.open(book, hand, type.getPath());
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.GRAY));
    }

    /** Its own class, so that a dedicated server never loads a screen. */
    private static final class Client {
        static void open(String book, InteractionHand hand, @Nullable String animal) {
            GuideScreen.open(book, hand, animal);
        }
    }
}
