package com.civilizations.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** An item with a story and, in the off hand, possibly additional health. */
public class LoreItem extends Item {
    private static final UUID HEALTH = UUID.fromString("4b1f0c3e-6d0a-4c53-9d53-6a1fd2c70a05");
    private final double health;

    public LoreItem(Properties properties, double health) {
        super(properties);
        this.health = health;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
        return slot == EquipmentSlot.OFFHAND && health > 0.0 ? ImmutableMultimap.of(Attributes.MAX_HEALTH,
                new AttributeModifier(HEALTH, "Bastion crest", health, AttributeModifier.Operation.ADDITION))
                : super.getAttributeModifiers(slot, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId(stack) + ".lore").withStyle(ChatFormatting.GRAY));
    }
}
