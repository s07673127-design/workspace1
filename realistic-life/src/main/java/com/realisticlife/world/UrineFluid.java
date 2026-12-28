package com.realisticlife.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.fluids.ForgeFlowingFluid;

/** Never flows into another fluid and is never washed away by one, so neighbouring water and lava stay as they are. */
public final class UrineFluid {
    private UrineFluid() {
    }

    public static final class Source extends ForgeFlowingFluid.Source {
        public Source(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean canSpreadTo(BlockGetter level, BlockPos from, BlockState fromState, Direction direction,
                                      BlockPos to, BlockState toState, FluidState toFluid, Fluid fluid) {
            return (toFluid.isEmpty() || toFluid.getType().isSame(this))
                    && super.canSpreadTo(level, from, fromState, direction, to, toState, toFluid, fluid);
        }

        @Override
        protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid,
                                            Direction direction) {
            return false;
        }
    }

    public static final class Flowing extends ForgeFlowingFluid.Flowing {
        public Flowing(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean canSpreadTo(BlockGetter level, BlockPos from, BlockState fromState, Direction direction,
                                      BlockPos to, BlockState toState, FluidState toFluid, Fluid fluid) {
            return (toFluid.isEmpty() || toFluid.getType().isSame(this))
                    && super.canSpreadTo(level, from, fromState, direction, to, toState, toFluid, fluid);
        }
    }
}
