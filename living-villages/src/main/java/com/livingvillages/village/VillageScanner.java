package com.livingvillages.village;

import com.livingvillages.config.VillageConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Looks at a few block columns per second, spread over the village, instead of searching it at once.
 * Only the surface is read and only in loaded chunks.
 */
public final class VillageScanner {
    /** Coprime to every possible area size that matters, so all columns are reached in a scattered order. */
    private static final int STRIDE = 7919;
    private static final int DARK_LIGHT = 3;

    private final Village village;
    private int step;

    VillageScanner(Village village) {
        this.village = village;
    }

    void tick(ServerLevel level, int columns) {
        int width = village.maxX() - village.minX() + 1;
        int depth = village.maxZ() - village.minZ() + 1;
        int area = width * depth;
        int stride = area % STRIDE == 0 ? 1 : STRIDE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < Math.min(columns, area); i++) {
            step = (step + 1) % area;
            int index = (int) ((long) step * stride % area);
            p.set(village.minX() + index % width, 0, village.minZ() + index / width);
            if (level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) {
                look(level, p);
            }
        }
    }

    private void look(ServerLevel level, BlockPos.MutableBlockPos column) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        BlockPos above = new BlockPos(column.getX(), top, column.getZ());
        if (Math.abs(top - village.center().getY()) > 40) {
            return;
        }
        BlockPos ground = above.below();
        BlockState floor = level.getBlockState(ground);
        BlockState plant = level.getBlockState(above);

        if (VillageConfig.GARDENING.get()) {
            if (plant.is(ModTags.WEEDS) && !village.data().isPlayerBlock(above)
                    && (village.nearPlace(above, 10) || roadsAround(level, ground) > 0 || farmlandAround(level, ground) > 0)) {
                village.found(Finding.WEED, above);
            } else if (plant.isAir() && (floor.is(Blocks.FARMLAND) || isLostFarmland(level, ground) && !village.data().isPlayerBlock(ground))) {
                village.found(Finding.EMPTY_FARMLAND, above);
            }
        }
        if (VillageConfig.ROAD_REPAIR.get()) {
            BlockPos gap = roadGap(level, ground);
            if (gap != null && !village.isDeclined(gap) && !village.data().isPlayerBlock(gap) && !village.data().isPlayerBlock(gap.above())) {
                village.found(Finding.ROAD_GAP, gap);
            }
        }
        if (VillageConfig.PATROLS.get() && plant.isAir() && isDark(level, ground)) {
            village.found(Finding.DARK, above);
        }
    }

    /** A torch may stand here: dark, on natural ground, beside a path or house, and not in anybody's way. */
    boolean isDark(ServerLevel level, BlockPos ground) {
        BlockPos above = ground.above();
        return level.getBrightness(LightLayer.BLOCK, above) <= DARK_LIGHT
                && level.getBlockState(ground).is(ModTags.GROUND)
                && !level.getBlockState(ground).is(ModTags.ROADS)
                && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                && !village.isDeclined(above)
                && !village.data().isPlayerArea(above, 2)
                && (roadsAround(level, ground) > 0 || village.nearPlace(above, 8));
    }

    /**
     * The path position missing in this column, if paths of the same height run on both sides of it. The column may be
     * a hole up to three blocks deep, or simply earth where the path is interrupted.
     */
    static BlockPos roadGap(ServerLevel level, BlockPos ground) {
        if (level.getBlockState(ground).is(ModTags.ROADS) || !level.getBlockState(ground.above()).canBeReplaced()
                || !level.getFluidState(ground.above()).isEmpty()) {
            return null;
        }
        for (int up = 0; up <= 3; up++) {
            BlockPos pos = ground.above(up);
            if (up == 0 && !level.getBlockState(pos).is(ModTags.GROUND)) {
                continue;
            }
            boolean across = isPath(level, pos.north()) && isPath(level, pos.south())
                    || isPath(level, pos.east()) && isPath(level, pos.west());
            if (across) {
                int count = 0;
                for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
                    if (isPath(level, p)) {
                        count++;
                    }
                }
                return count >= 3 ? pos : null;
            }
        }
        return null;
    }

    private static boolean isPath(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.DIRT_PATH);
    }

    private static int roadsAround(ServerLevel level, BlockPos ground) {
        int count = 0;
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-1, -1, -1), ground.offset(1, 1, 1))) {
            if (level.getBlockState(p).is(Blocks.DIRT_PATH)) {
                count++;
            }
        }
        return count;
    }

    /** Trampled or dried out: plain dirt inside a field that still has water nearby. */
    public static boolean isLostFarmland(ServerLevel level, BlockPos ground) {
        if (!level.getBlockState(ground).is(Blocks.DIRT) || farmlandAround(level, ground) < 2) {
            return false;
        }
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-4, 0, -4), ground.offset(4, 1, 4))) {
            if (level.getFluidState(p).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static int farmlandAround(ServerLevel level, BlockPos ground) {
        int count = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(ground.relative(d)).is(Blocks.FARMLAND)) {
                count++;
            }
        }
        return count;
    }
}
