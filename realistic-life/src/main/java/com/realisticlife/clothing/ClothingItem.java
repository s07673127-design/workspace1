package com.realisticlife.clothing;

import com.realisticlife.life.PlayerLife;
import com.realisticlife.toilet.ToiletNeed;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A garment for one of the four clothing slots. Right click washes it in a water source or puts it on. */
public class ClothingItem extends Item {
    private final ClothingType type;
    private final String texture;
    private final boolean femaleOnly;

    /** @param texture name of the worn textures, followed by the stage of dirt */
    public ClothingItem(ClothingType type, String texture, boolean femaleOnly, Properties properties) {
        super(properties.stacksTo(1));
        this.type = type;
        this.texture = texture;
        this.femaleOnly = femaleOnly;
    }

    public String texture() {
        return texture;
    }

    /** Whether the character, not the state of the item, allows wearing this. */
    public boolean fits(PlayerLife life) {
        return type.isAvailable(life) && (!femaleOnly || life.isFemale() && life.isAdult());
    }

    public ClothingType type() {
        return type;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK && Contamination.isDirty(stack)) {
            BlockState state = level.getBlockState(hit.getBlockPos());
            if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
                ClothingWashing.wash(level, player, hit.getBlockPos(), stack);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
        }
        PlayerLife life = PlayerLife.get(player);
        if (life == null || !life.canWear(stack) || !life.clothing().getStackInSlot(type.ordinal()).isEmpty()) {
            if (!level.isClientSide && Contamination.isRuined(stack)) {
                player.displayClientMessage(Component.translatable("message.realisticlife.too_dirty"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 1.0F, 1.0F);
        if (!level.isClientSide) {
            life.clothing().setStackInSlot(type.ordinal(), stack.split(1));
            return InteractionResultHolder.success(ItemStack.EMPTY);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        int stage = Contamination.stage(stack);
        lines.add(Component.translatable("tooltip.realisticlife.stage." + stage)
                .withStyle(stage == Contamination.CLEAN ? ChatFormatting.GREEN
                        : stage == Contamination.RUINED ? ChatFormatting.RED : ChatFormatting.YELLOW));
        for (ToiletNeed need : ToiletNeed.values()) {
            lines.add(Component.translatable("tooltip.realisticlife." + need.id(), Contamination.count(stack, need),
                    Contamination.limit(need)).withStyle(ChatFormatting.GRAY));
        }
        if (stage == Contamination.RUINED) {
            lines.add(Component.translatable("tooltip.realisticlife.wash").withStyle(ChatFormatting.GRAY));
        }
    }
}
