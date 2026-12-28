package com.civilizations.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Remembers a place (sneak and use) and brings its owner back to it, within the same dimension. */
public class MemoryPearlItem extends Item {
    private static final String PLACE = "Place";
    private static final int COOLDOWN = 20 * 60;

    public MemoryPearlItem(Properties properties) {
        super(properties);
    }

    @Nullable
    private static GlobalPos place(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null || !tag.contains(PLACE) ? null
                : GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(PLACE)).result().orElse(null);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (!(user instanceof ServerPlayer player)) {
            return InteractionResultHolder.success(stack);
        }
        if (player.isSecondaryUseActive()) {
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, GlobalPos.of(level.dimension(), player.blockPosition())).result()
                    .ifPresent(tag -> stack.getOrCreateTag().put(PLACE, tag));
            say(player, "bound");
            level.playSound(null, player.blockPosition(), SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 0.7F, 1.2F);
            return InteractionResultHolder.success(stack);
        }
        GlobalPos place = place(stack);
        if (place == null || place.dimension() != level.dimension()) {
            say(player, place == null ? "empty" : "wrong_world");
            return InteractionResultHolder.fail(stack);
        }
        BlockPos pos = place.pos();
        ServerLevel target = player.serverLevel();
        target.getChunk(pos);
        if (!target.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(pos.getX() + 0.5, pos.getY(),
                pos.getZ() + 0.5))) {
            say(player, "blocked");
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.stopRiding();
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.resetFallDistance();
        level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.getCooldowns().addCooldown(this, COOLDOWN);
        stack.hurtAndBreak(1, player, owner -> owner.broadcastBreakEvent(hand));
        return InteractionResultHolder.consume(stack);
    }

    private static void say(Player player, String message) {
        player.displayClientMessage(Component.translatable("message.civilizations.pearl." + message), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos place = place(stack);
        tooltip.add(place == null ? Component.translatable("tooltip.civilizations.memory_pearl").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.civilizations.memory_pearl.bound", place.pos().toShortString())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return place(stack) != null || super.isFoil(stack);
    }
}
