package com.livingvillages.village;

import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The wall around a village: a rectangle that follows the terrain. It stands only on natural ground, leaves an open
 * gate in the middle of every side and wherever a path crosses, and skips water, buildings and anything of a player.
 */
public final class WallPlan {
    private static final int MARGIN = 6;
    private static final int UNKNOWN = Integer.MIN_VALUE;
    private static final int SKIPPED = Integer.MIN_VALUE + 1;
    private static final int LOOKS_PER_CALL = 24;

    /** A wall block that is still missing. */
    public record Piece(BlockPos pos, BlockState state) {
    }

    private final Village village;
    private int x0;
    private int z0;
    private int x1;
    private int z1;
    /** Ground height of every column, once somebody looked at it. */
    private int[] ground = new int[0];
    private int cursor;
    private int builtSinceStart;
    private long restUntil;

    WallPlan(Village village) {
        this.village = village;
    }

    private void create() {
        x0 = village.minX() - MARGIN;
        x1 = village.maxX() + MARGIN;
        z0 = village.minZ() - MARGIN;
        z1 = village.maxZ() + MARGIN;
        ground = new int[2 * (x1 - x0) + 2 * (z1 - z0)];
        Arrays.fill(ground, UNKNOWN);
        cursor = 0;
        village.changed();
    }

    public int length() {
        return ground.length;
    }

    public int cursor() {
        return cursor;
    }

    public boolean isResting(long now) {
        return now < restUntil;
    }

    /** True when the position belongs to the wall, so a player taking it away can be respected. */
    public boolean covers(BlockPos pos) {
        if (ground.length == 0 || pos.getX() < x0 || pos.getX() > x1 || pos.getZ() < z0 || pos.getZ() > z1) {
            return false;
        }
        boolean edge = pos.getX() == x0 || pos.getX() == x1 || pos.getZ() == z0 || pos.getZ() == z1;
        if (!edge) {
            return false;
        }
        int g = ground[index(pos.getX(), pos.getZ())];
        return g != UNKNOWN && g != SKIPPED && pos.getY() > g && pos.getY() <= g + 4;
    }

    /** The next missing block. Looks at a few columns only; null means "nothing in this stretch". */
    @Nullable
    public Piece next(ServerLevel level) {
        if (ground.length == 0) {
            create();
        }
        for (int i = 0; i < LOOKS_PER_CALL; i++) {
            BlockPos column = column(cursor);
            if (level.isLoaded(column)) {
                Piece piece = missing(level, cursor, column);
                if (piece != null) {
                    return piece;
                }
            }
            cursor++;
            if (cursor >= ground.length) {
                // One round is done. A finished wall is only checked again now and then.
                cursor = 0;
                restUntil = level.getGameTime() + (builtSinceStart == 0 ? 6000 : 600);
                builtSinceStart = 0;
                village.changed();
                return null;
            }
        }
        village.changed();
        return null;
    }

    public void built() {
        builtSinceStart++;
        village.changed();
    }

    /** Goes on with the next column, when this one cannot be reached. */
    public void skipColumn() {
        cursor = (cursor + 1) % ground.length;
    }

    @Nullable
    private Piece missing(ServerLevel level, int index, BlockPos column) {
        if (ground[index] == UNKNOWN) {
            ground[index] = survey(level, index, column);
        }
        if (ground[index] == SKIPPED) {
            return null;
        }
        BlockPos base = column.atY(ground[index]);
        BlockState floor = level.getBlockState(base);
        if (!floor.is(ModTags.GROUND)) {
            // Somebody changed the ground here since then.
            return null;
        }
        boolean sandy = floor.is(net.minecraft.tags.BlockTags.SAND) || floor.is(Blocks.SANDSTONE);
        Block stone = sandy ? Blocks.SANDSTONE : Blocks.COBBLESTONE;
        Block top = sandy ? Blocks.SANDSTONE_WALL : Blocks.COBBLESTONE_WALL;
        for (int h = 1; h <= 4; h++) {
            BlockPos pos = base.above(h);
            Block wanted = h <= 2 ? stone : h == 3 ? top : Blocks.TORCH;
            if (h == 4 && index % 12 != 0) {
                return null;
            }
            BlockState now = level.getBlockState(pos);
            if (now.is(wanted)) {
                continue;
            }
            if (!now.canBeReplaced() || !level.getFluidState(pos).isEmpty() || village.isDeclined(pos)
                    || village.data().isPlayerArea(pos, 1)) {
                return null;
            }
            return new Piece(pos, wanted.defaultBlockState());
        }
        return null;
    }

    private int survey(ServerLevel level, int index, BlockPos column) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) - 1;
        BlockPos base = column.atY(y);
        if (Math.abs(y - village.center().getY()) > 32 || isGate(index) || village.nearPlace(base, 4)
                || !level.getFluidState(base).isEmpty() || !level.getFluidState(base.above()).isEmpty()
                || !level.getBlockState(base).is(ModTags.GROUND)) {
            return SKIPPED;
        }
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-1, -1, -1), base.offset(1, 1, 1))) {
            if (level.getBlockState(p).is(Blocks.DIRT_PATH)) {
                return SKIPPED;
            }
        }
        return y;
    }

    private boolean isGate(int index) {
        BlockPos c = column(index);
        int mx = (x0 + x1) / 2;
        int mz = (z0 + z1) / 2;
        return (c.getZ() == z0 || c.getZ() == z1) && Math.abs(c.getX() - mx) <= 1
                || (c.getX() == x0 || c.getX() == x1) && Math.abs(c.getZ() - mz) <= 1;
    }

    private BlockPos column(int i) {
        int w = x1 - x0;
        int d = z1 - z0;
        int y = village.center().getY();
        if (i < w) {
            return new BlockPos(x0 + i, y, z0);
        }
        i -= w;
        if (i < d) {
            return new BlockPos(x1, y, z0 + i);
        }
        i -= d;
        if (i < w) {
            return new BlockPos(x1 - i, y, z1);
        }
        return new BlockPos(x0, y, z1 - (i - w));
    }

    private int index(int x, int z) {
        int w = x1 - x0;
        int d = z1 - z0;
        if (z == z0 && x < x1) {
            return x - x0;
        }
        if (x == x1 && z < z1) {
            return w + z - z0;
        }
        if (z == z1 && x > x0) {
            return w + d + x1 - x;
        }
        return 2 * w + d + z1 - z;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (ground.length > 0) {
            tag.putIntArray("Area", new int[] {x0, z0, x1, z1});
            tag.putIntArray("Ground", ground);
            tag.putInt("Cursor", cursor);
            tag.putInt("Built", builtSinceStart);
            tag.putLong("RestUntil", restUntil);
        }
        return tag;
    }

    void load(CompoundTag tag) {
        int[] area = tag.getIntArray("Area");
        int[] heights = tag.getIntArray("Ground");
        if (area.length != 4 || heights.length != 2 * (area[2] - area[0]) + 2 * (area[3] - area[1]) || heights.length == 0) {
            return;
        }
        x0 = area[0];
        z0 = area[1];
        x1 = area[2];
        z1 = area[3];
        ground = heights;
        cursor = Math.floorMod(tag.getInt("Cursor"), heights.length);
        builtSinceStart = tag.getInt("Built");
        restUntil = tag.getLong("RestUntil");
    }
}
