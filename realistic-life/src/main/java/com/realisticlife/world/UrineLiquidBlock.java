package com.realisticlife.world;

import com.realisticlife.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Taking a temporary source with a bucket brings the original water back at once instead of losing it. */
public class UrineLiquidBlock extends LiquidBlock {
    public UrineLiquidBlock(Properties properties) {
        super(ModFluids.SOURCE, properties);
    }

    @Override
    public ItemStack pickupBlock(LevelAccessor level, BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server && TemporaryBlocks.get(server).restoreNow(server, pos)) {
            return new ItemStack(ModFluids.BUCKET.get());
        }
        return super.pickupBlock(level, pos, state);
    }
}
