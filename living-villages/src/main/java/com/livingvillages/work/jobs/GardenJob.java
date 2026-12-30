package com.livingvillages.work.jobs;

import com.livingvillages.village.Finding;
import com.livingvillages.village.ModTags;
import com.livingvillages.village.Village;
import com.livingvillages.village.VillageScanner;
import com.livingvillages.work.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Mows tall grass and replants farmland. */
public final class GardenJob extends PlacingJob {
    private static final double RANGE = 32.0;

    public GardenJob(Village village, Villager worker) {
        super(Role.GARDENER, village, worker);
    }

    @Override
    protected BlockPos next() {
        // Crops first, then the closest grass.
        for (Finding kind : new Finding[] {Finding.EMPTY_FARMLAND, Finding.WEED}) {
            BlockPos pos = village.takeFinding(kind, worker.blockPosition(), RANGE);
            while (pos != null && !isValid(pos)) {
                pos = village.takeFinding(kind, worker.blockPosition(), RANGE);
            }
            if (pos != null) {
                return pos;
            }
        }
        return null;
    }

    @Override
    protected boolean isValid(BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(ModTags.WEEDS) || state.isAir()
                && (level.getBlockState(pos.below()).is(Blocks.FARMLAND) || VillageScanner.isLostFarmland(level, pos.below()));
    }

    @Override
    protected ItemStack toolFor(BlockPos pos) {
        return new ItemStack(Items.IRON_HOE);
    }

    @Override
    protected void work(BlockPos pos) {
        if (level.getBlockState(pos).is(ModTags.WEEDS)) {
            level.destroyBlock(pos, false, worker);
            if (worker.getRandom().nextInt(6) == 0) {
                worker.getInventory().addItem(new ItemStack(Items.WHEAT_SEEDS));
            }
            return;
        }
        if (!level.getBlockState(pos.below()).is(Blocks.FARMLAND)) {
            level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
            level.playSound(null, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        BlockState crop = crop(pos);
        level.setBlockAndUpdate(pos, crop);
        level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** What grows next to it, then what the farmer carries, then wheat. */
    private BlockState crop(BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            if (level.getBlockState(p).getBlock() instanceof CropBlock crop) {
                return crop.defaultBlockState();
            }
        }
        SimpleContainer bag = worker.getInventory();
        for (int i = 0; i < bag.getContainerSize(); i++) {
            if (bag.getItem(i).getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock crop) {
                bag.removeItem(i, 1);
                return crop.defaultBlockState();
            }
        }
        return Blocks.WHEAT.defaultBlockState();
    }

    @Override
    protected int ticksPerBlock() {
        return 16;
    }

    @Override
    protected int maxBlocks() {
        return 20;
    }
}
