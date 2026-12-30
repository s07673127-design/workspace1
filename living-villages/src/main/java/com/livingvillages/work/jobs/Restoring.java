package com.livingvillages.work.jobs;

import com.livingvillages.village.Damage;
import com.livingvillages.village.Village;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.sounds.SoundSource;

/** Puts blocks into the world the way a careful builder does. */
final class Restoring {
    private Restoring() {
    }

    /** True when the block may stand there right now: free and supported. */
    static boolean canPlace(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState now = level.getBlockState(pos);
        return now.canBeReplaced() && !now.is(state.getBlock()) && state.canSurvive(level, pos);
    }

    static void place(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState fitted = Block.updateFromNeighbourShapes(state, level, pos);
        if (fitted.isAir()) {
            return;
        }
        level.setBlock(pos, fitted, Block.UPDATE_ALL);
        SoundType sound = state.getSoundType(level, pos, null);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
    }

    /** Doors and beds have two halves that must be placed together. False when the other half cannot be placed. */
    static boolean placeDamaged(ServerLevel level, Village village, BlockPos pos, BlockState state) {
        BlockPos other = otherHalf(pos, state);
        if (other == null) {
            place(level, pos, state);
            return true;
        }
        Damage half = village.damageAt(other);
        if (half == null || !half.state().is(state.getBlock()) || !level.getBlockState(other).canBeReplaced()) {
            return false;
        }
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(other, half.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        SoundType sound = state.getSoundType(level, pos, null);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        village.forgetDamage(other);
        return true;
    }

    private static BlockPos otherHalf(BlockPos pos, BlockState state) {
        if (state.hasProperty(DoorBlock.HALF)) {
            return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        }
        if (state.hasProperty(BedBlock.PART)) {
            Direction facing = state.getValue(BedBlock.FACING);
            return pos.relative(state.getValue(BedBlock.PART) == BedPart.FOOT ? facing : facing.getOpposite());
        }
        return null;
    }
}
