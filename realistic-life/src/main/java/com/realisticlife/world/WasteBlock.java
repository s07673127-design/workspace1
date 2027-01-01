package com.realisticlife.world;

import com.realisticlife.config.CommonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;

/** Environmental object of one to five layers. Breaking it returns one item per layer. */
public class WasteBlock extends Block {
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, 5);
    /** Where in the block the pile lies: 0 west or north, 1 middle, 2 east or south; 5 pixels apart. */
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2);
    public static final IntegerProperty Z = IntegerProperty.create("z", 0, 2);
    private static final double STEP = 5.0 / 16.0;
    /** Height of the older layers, on which the fresh heap of each layer lies, in pixels. */
    private static final double[] GROUND = {0.0, 2.4, 4.264, 6.056, 7.762};
    private static final VoxelShape[] SHAPES = Arrays.stream(GROUND).mapToObj(ground -> box(2.5, 0, 2.5, 13.5, ground + 4.0, 13.5))
            .toArray(VoxelShape[]::new);

    public WasteBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 1).setValue(X, 1).setValue(Z, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYERS, X, Z);
    }

    /** A new pile as close as possible to this place within the block. */
    public BlockState at(BlockPos pos, Vec3 place) {
        return defaultBlockState().setValue(X, cell(place.x - pos.getX())).setValue(Z, cell(place.z - pos.getZ()));
    }

    private static int cell(double inside) {
        return Mth.clamp(1 + (int) Math.round((inside - 0.5) / STEP), 0, 2);
    }

    /** Height on which the fresh heap of this layer lies, in blocks. */
    public static double ground(int layer) {
        return GROUND[Mth.clamp(layer, 1, 5) - 1] / 16.0;
    }

    /** Middle of the pile on the ground. */
    public static Vec3 middle(BlockState state, BlockPos pos) {
        return new Vec3(pos.getX() + 0.5 + (state.getValue(X) - 1) * STEP, pos.getY(), pos.getZ() + 0.5 + (state.getValue(Z) - 1) * STEP);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(LAYERS) - 1].move((state.getValue(X) - 1) * STEP, 0.0, (state.getValue(Z) - 1) * STEP);
    }

    /** Placing the collected item on an existing pile adds a layer to it, like snow. */
    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().is(asItem()) && state.getValue(LAYERS) < CommonConfig.MAX_LAYERS.get() && !context.isSecondaryUseActive();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        return state.is(this) ? state.setValue(LAYERS, Math.min(5, state.getValue(LAYERS) + 1)) : defaultBlockState();
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }
}
