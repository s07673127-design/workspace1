package com.wildcrownpeoples.city;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;

/**
 * All blocks of one city, worked out from a seed and the height of the ground below each tree. Places are relative to the
 * middle of the city, heights are those of the world. The same numbers always give the same city, in whatever order the
 * chunks are made.
 */
public final class CityPlan {
    public static final int TREES = 6;
    public static final int REACH = 54;
    static final int TALL = 66;
    private static final int DECK = 20;
    private static final int HALL = 34;
    private static final int DISTANCE = 35;
    private static final double TAU = Math.PI * 2;

    public final Long2ObjectLinkedOpenHashMap<BlockState> blocks = new Long2ObjectLinkedOpenHashMap<>();
    /** Places for elves to stand; the first is for the leader. */
    public final List<BlockPos> elves = new ArrayList<>();
    public final List<BlockPos> chests = new ArrayList<>();

    private final RandomSource random;
    private final BlockState log;
    private final BlockState planks;
    private final BlockState slab;
    private final BlockState fence;
    private final BlockState leaves;
    private final BlockState wall;
    private final BlockState roof;

    public static BlockPos foot(long seed, int tree) {
        if (tree == 0) {
            return BlockPos.ZERO;
        }
        double angle = (tree - 1) * TAU / (TREES - 1) + (seed & 1023) / 1023.0 * TAU;
        return new BlockPos(Mth.floor(Math.cos(angle) * DISTANCE), 0, Mth.floor(Math.sin(angle) * DISTANCE));
    }

    /** Decks all lie at the same height, so the city stands level above a slope. */
    public static int deck(int[] grounds) {
        int highest = grounds[0];
        for (int i = 1; i < grounds.length; i++) {
            highest = Math.max(highest, Math.min(grounds[i], grounds[0] + 14));
        }
        return highest + DECK;
    }

    public CityPlan(long seed, int[] grounds) {
        random = RandomSource.create(seed);
        Block[][] woods = {
                {Blocks.OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_FENCE, Blocks.OAK_LEAVES, Blocks.STRIPPED_OAK_LOG, Blocks.SPRUCE_SLAB},
                {Blocks.SPRUCE_LOG, Blocks.OAK_PLANKS, Blocks.OAK_SLAB, Blocks.OAK_FENCE, Blocks.AZALEA_LEAVES, Blocks.STRIPPED_SPRUCE_LOG, Blocks.DARK_OAK_SLAB},
                {Blocks.DARK_OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, Blocks.DARK_OAK_LEAVES, Blocks.STRIPPED_BIRCH_LOG, Blocks.OAK_SLAB}};
        Block[] wood = woods[random.nextInt(woods.length)];
        log = wood[0].defaultBlockState();
        planks = wood[1].defaultBlockState();
        slab = wood[2].defaultBlockState();
        fence = wood[3].defaultBlockState();
        leaves = wood[4].defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1);
        wall = wood[5].defaultBlockState();
        roof = wood[6].defaultBlockState();

        int deck = deck(grounds);
        int hall = deck + HALL - DECK;
        for (int i = 0; i < TREES; i++) {
            BlockPos foot = foot(seed, i);
            double radius = i == 0 ? 5 : 3.5;
            crown(foot, deck + (i == 0 ? 36 : 20 + random.nextInt(7)), i == 0 ? 15 : 10);
            trunk(foot, Math.min(grounds[i], deck - 6), deck + (i == 0 ? 36 : 20), radius);
        }
        for (int i = 0; i < TREES; i++) {
            platform(foot(seed, i), deck, i == 0 ? 5 : 3, i == 0 ? 12 : 11);
        }
        platform(BlockPos.ZERO, hall, 5, 10);
        for (int i = 1; i < TREES; i++) {
            bridge(foot(seed, i), deck);
        }
        double start = Math.atan2(foot(seed, 1).getZ(), foot(seed, 1).getX()) + Math.PI / 5;
        stairs(BlockPos.ZERO, Math.min(grounds[0], deck - 6), deck, 5, start);
        stairs(BlockPos.ZERO, deck + 1, hall, 5, start + 4.8);
        for (int i = 1; i < TREES; i++) {
            huts(foot(seed, i), deck);
        }
        // Beside the stairs, never in their opening.
        elves.add(0, around(start + 4.8 + 1.2, 8, hall + 1));
        elves.add(around(start + 4.8 + 2.4, 8, hall + 1));
        elves.add(around(start + 2.2, 10, deck + 1));
        elves.add(around(start + 3.4, 10, deck + 1));
        // A lantern may not stand where somebody lives.
        for (BlockPos elf : elves) {
            set(elf.getX(), elf.getY(), elf.getZ(), null);
            set(elf.getX(), elf.getY() + 1, elf.getZ(), null);
        }
        closeRailings();
        joinFences();
    }

    private static BlockPos around(double angle, int radius, int y) {
        return new BlockPos((int) Math.round(Math.cos(angle) * radius), y, (int) Math.round(Math.sin(angle) * radius));
    }

    private void set(double x, int y, double z, BlockState state) {
        blocks.put(BlockPos.asLong(Mth.floor(x), y, Mth.floor(z)), state);
    }

    private BlockState get(int x, int y, int z) {
        return blocks.get(BlockPos.asLong(x, y, z));
    }

    private void trunk(BlockPos foot, int ground, int top, double radius) {
        for (int y = ground - 8; y <= top; y++) {
            double up = Math.max(0, (y - ground) / (double) (top - ground));
            // Wide at the roots, thinner towards the top.
            double r = radius * (1 - 0.45 * Math.max(0, up - 0.55) / 0.45) + Math.max(0, 3 - (y - ground) * 0.7) * (y >= ground ? 1 : 0.6);
            disc(foot, y, r, log);
        }
        for (int i = 0; i < 6; i++) {
            double angle = i * TAU / 6 + random.nextDouble();
            line(foot.getX() + Math.cos(angle) * radius, ground + 2, foot.getZ() + Math.sin(angle) * radius,
                    foot.getX() + Math.cos(angle) * (radius + 6), ground - 4, foot.getZ() + Math.sin(angle) * (radius + 6), log);
        }
    }

    private void disc(BlockPos middle, int y, double radius, BlockState state) {
        int reach = Mth.ceil(radius);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (x * x + z * z <= radius * radius + 0.5) {
                    set(middle.getX() + x, y, middle.getZ() + z, state);
                }
            }
        }
    }

    private void line(double x, double y, double z, double toX, double toY, double toZ, BlockState state) {
        int steps = Mth.ceil(Math.max(Math.abs(toX - x), Math.max(Math.abs(toY - y), Math.abs(toZ - z))));
        boolean flat = Math.abs(toY - y) < Math.max(Math.abs(toX - x), Math.abs(toZ - z));
        BlockState turned = state.hasProperty(RotatedPillarBlock.AXIS) && flat
                ? state.setValue(RotatedPillarBlock.AXIS, Math.abs(toX - x) > Math.abs(toZ - z) ? Direction.Axis.X : Direction.Axis.Z) : state;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) Math.max(1, steps);
            set(x + (toX - x) * t, Mth.floor(y + (toY - y) * t), z + (toZ - z) * t, turned);
            set(x + (toX - x) * t, Mth.floor(y + (toY - y) * t) - 1, z + (toZ - z) * t, turned);
        }
    }

    private void crown(BlockPos foot, int top, int wide) {
        blob(foot.getX(), top, foot.getZ(), wide * 0.62, 6);
        int arms = wide > 12 ? 9 : 6;
        for (int i = 0; i < arms; i++) {
            double angle = i * TAU / arms + random.nextDouble() * 0.5;
            double far = wide * (0.7 + random.nextDouble() * 0.35);
            double x = foot.getX() + Math.cos(angle) * far;
            double z = foot.getZ() + Math.sin(angle) * far;
            int y = top - 5 + random.nextInt(6);
            blob(x, y + 1, z, 4.5 + random.nextDouble() * 2, 3.5);
            line(foot.getX(), top - 9, foot.getZ(), x, y, z, log);
        }
    }

    private void blob(double x, double y, double z, double wide, double high) {
        int reach = Mth.ceil(wide);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -Mth.ceil(high); dy <= Mth.ceil(high); dy++) {
                    double d = (dx * dx + dz * dz) / (wide * wide) + dy * dy / (high * high);
                    if (d < 0.75 || d < 1 && random.nextInt(3) > 0) {
                        long at = BlockPos.asLong(Mth.floor(x + dx), Mth.floor(y + dy), Mth.floor(z + dz));
                        blocks.putIfAbsent(at, leaves);
                    }
                }
            }
        }
    }

    /** A round deck around a trunk, with beams below, a railing and lanterns. */
    private void platform(BlockPos foot, int y, int trunk, int wide) {
        for (int x = -wide; x <= wide; x++) {
            for (int z = -wide; z <= wide; z++) {
                int d = x * x + z * z;
                if (d > wide * wide + 2 || log.equals(get(foot.getX() + x, y, foot.getZ() + z))) {
                    continue;
                }
                set(foot.getX() + x, y, foot.getZ() + z, planks);
                for (int up = 1; up <= 4; up++) {
                    set(foot.getX() + x, y + up, foot.getZ() + z, null);
                }
                boolean edge = (Math.abs(x) + 1) * (Math.abs(x) + 1) + (Math.abs(z) + 1) * (Math.abs(z) + 1) > wide * wide + 2;
                if (edge) {
                    set(foot.getX() + x, y + 1, foot.getZ() + z, fence);
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            double angle = i * TAU / 8 + 0.2;
            double c = Math.cos(angle);
            double s = Math.sin(angle);
            line(foot.getX() + c * trunk, y - 5, foot.getZ() + s * trunk, foot.getX() + c * (wide - 1), y - 1, foot.getZ() + s * (wide - 1), log);
            hang(foot.getX() + Mth.floor(c * (wide - 2)), y - 3, foot.getZ() + Mth.floor(s * (wide - 2)));
            int x = foot.getX() + Mth.floor(c * (trunk + 2.5));
            int z = foot.getZ() + Mth.floor(s * (trunk + 2.5));
            if (i % 2 == 0 && planks.equals(get(x, y, z))) {
                set(x, y + 1, z, fence);
                set(x, y + 2, z, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    private void hang(int x, int y, int z) {
        for (int up = 1; up <= 6; up++) {
            BlockState above = get(x, y + up, z);
            if (above != null && !above.is(leaves.getBlock())) {
                for (int i = 1; i < up; i++) {
                    set(x, y + i, z, Blocks.CHAIN.defaultBlockState());
                }
                set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                return;
            }
        }
    }

    private void bridge(BlockPos foot, int y) {
        double length = Math.sqrt(foot.getX() * foot.getX() + foot.getZ() * foot.getZ());
        double dx = foot.getX() / length;
        double dz = foot.getZ() / length;
        // First the railings, then the way, which also opens the railings of both decks.
        for (int pass = 0; pass < 2; pass++) {
            for (double at = 10; at <= length - 8; at += 0.4) {
                for (double side = pass == 0 ? -2.3 : -1.3; side <= (pass == 0 ? 2.4 : 1.4); side += pass == 0 ? 4.6 : 0.4) {
                    double x = dx * at - dz * side + 0.5;
                    double z = dz * at + dx * side + 0.5;
                    if (pass == 0) {
                        if (!planks.equals(get(Mth.floor(x), y, Mth.floor(z)))) {
                            set(x, y, z, planks);
                            set(x, y + 1, z, fence);
                        }
                    } else {
                        set(x, y, z, planks);
                        for (int up = 1; up <= 4; up++) {
                            set(x, y + up, z, null);
                        }
                    }
                }
            }
        }
        for (double at = 15; at < length - 11; at += 6) {
            int x = Mth.floor(dx * at + 0.5);
            int z = Mth.floor(dz * at + 0.5);
            set(x, y - 1, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }

    /** Winding stairs of slabs around a trunk, half a block up for each block along. */
    private void stairs(BlockPos foot, int from, int to, int trunk, double start) {
        double middle = trunk + 2.2;
        int steps = (to - from) * 2 + 1;
        for (int i = -6; i <= steps; i++) {
            int half = Math.max(0, i);
            // Ends at the turn given by start; the last step is level with the deck.
            double angle = start - (steps - i) / (middle + 0.4);
            int y = from + half / 2;
            BlockState step = slab.setValue(SlabBlock.TYPE, half % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP);
            for (double r = trunk + 1; r <= trunk + 3.2; r += 0.4) {
                for (double more = 0; more < 1; more += 0.34) {
                    double a = angle + more / (middle + 0.4);
                    int x = Mth.floor(foot.getX() + Math.cos(a) * r + 0.5);
                    int z = Mth.floor(foot.getZ() + Math.sin(a) * r + 0.5);
                    if (log.equals(get(x, y, z)) && r < trunk + 1.4) {
                        continue;
                    }
                    set(x, y, z, step);
                    for (int up = 1; up <= 3; up++) {
                        BlockState above = get(x, y + up, z);
                        if (above == null || !above.is(slab.getBlock()) && !(above.is(log.getBlock()) && r < trunk + 1.4)) {
                            set(x, y + up, z, null);
                        }
                    }
                }
            }
            if (i % 12 == 6) {
                int x = Mth.floor(foot.getX() + Math.cos(angle) * (trunk + 3.9) + 0.5);
                int z = Mth.floor(foot.getZ() + Math.sin(angle) * (trunk + 3.9) + 0.5);
                if (get(x, y, z) == null) {
                    set(x, y, z, fence);
                    set(x, y + 1, z, Blocks.LANTERN.defaultBlockState());
                }
            }
        }
    }

    /** Two huts on a deck, on the side away from the middle. */
    private void huts(BlockPos foot, int y) {
        double out = Math.atan2(foot.getZ(), foot.getX());
        for (int i = 0; i < 2; i++) {
            double angle = out + (i == 0 ? -0.95 : 0.95);
            int x = foot.getX() + (int) Math.round(Math.cos(angle) * 8.4);
            int z = foot.getZ() + (int) Math.round(Math.sin(angle) * 8.4);
            // The way in looks to the trunk.
            Direction in = Direction.getNearest(foot.getX() - x, 0, foot.getZ() - z);
            hut(x, y, z, in, i == 0);
            elves.add(new BlockPos(x, y + 1, z).relative(in, 1));
        }
        int x = foot.getX() - (int) Math.round(Math.cos(out) * 6);
        int z = foot.getZ() - (int) Math.round(Math.sin(out) * 6);
        elves.add(new BlockPos(x, y + 1, z));
    }

    private void hut(int x, int y, int z, Direction in, boolean chest) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                set(x + dx, y, z + dz, planks);
                boolean side = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                for (int up = 1; up <= 3; up++) {
                    boolean window = up == 2 && !corner && (dx == 0 || dz == 0);
                    set(x + dx, y + up, z + dz, !side ? null : corner ? log : window ? Blocks.GLASS_PANE.defaultBlockState() : up == 3 ? planks : wall);
                }
            }
        }
        for (int up = 1; up <= 2; up++) {
            set(x + in.getStepX() * 2, y + up, z + in.getStepZ() * 2, null);
            set(x + in.getStepX() * 3, y + up, z + in.getStepZ() * 3, null);
        }
        for (int layer = 0; layer < 4; layer++) {
            int r = 3 - layer;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    set(x + dx, y + 4 + layer / 2, z + dz, roof.setValue(SlabBlock.TYPE, layer % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP));
                }
            }
        }
        // Solid where two layers of the roof meet.
        for (int layer = 1; layer < 4; layer += 2) {
            int r = 3 - layer;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    set(x + dx, y + 4 + layer / 2, z + dz, roof.setValue(SlabBlock.TYPE, SlabType.DOUBLE));
                }
            }
        }
        set(x, y + 3, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        Direction right = in.getClockWise();
        BlockPos back = new BlockPos(x, y + 1, z).relative(in.getOpposite());
        BlockPos pillow = back.relative(right);
        BlockState bed = Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING, right);
        blocks.put(pillow.asLong(), bed.setValue(BedBlock.PART, BedPart.HEAD));
        blocks.put(back.asLong(), bed.setValue(BedBlock.PART, BedPart.FOOT));
        BlockPos corner = back.relative(right.getOpposite());
        if (chest) {
            blocks.put(corner.asLong(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, in));
            chests.add(corner);
        } else {
            blocks.put(corner.asLong(), Blocks.FLOWERING_AZALEA.defaultBlockState());
        }
    }

    /** Railings that only touch at a corner leave a gap to fall through; one more piece on the outside closes it. */
    private void closeRailings() {
        for (long key : blocks.keySet().toLongArray()) {
            if (!fenced(key)) {
                continue;
            }
            BlockPos at = BlockPos.of(key);
            for (int side = -1; side <= 1; side += 2) {
                BlockPos across = at.offset(1, 0, side);
                BlockPos one = at.offset(1, 0, 0);
                BlockPos two = at.offset(0, 0, side);
                if (!fenced(across.asLong()) || fenced(one.asLong()) || fenced(two.asLong())) {
                    continue;
                }
                for (BlockPos gap : new BlockPos[]{one, two}) {
                    if (!blocks.containsKey(gap.asLong()) && !blocks.containsKey(gap.below().asLong())) {
                        blocks.put(gap.asLong(), fence);
                        blocks.put(gap.below().asLong(), planks);
                        break;
                    }
                }
            }
        }
    }

    private boolean fenced(long at) {
        BlockState state = blocks.get(at);
        return state != null && state.is(fence.getBlock());
    }

    private void joinFences() {
        for (var entry : blocks.long2ObjectEntrySet()) {
            BlockState state = entry.getValue();
            if (state == null || !state.is(fence.getBlock())) {
                continue;
            }
            BlockPos at = BlockPos.of(entry.getLongKey());
            entry.setValue(state.setValue(FenceBlock.NORTH, joins(at.north())).setValue(FenceBlock.SOUTH, joins(at.south()))
                    .setValue(FenceBlock.WEST, joins(at.west())).setValue(FenceBlock.EAST, joins(at.east())));
        }
        for (var entry : blocks.long2ObjectEntrySet()) {
            BlockState state = entry.getValue();
            if (state != null && state.is(Blocks.GLASS_PANE)) {
                BlockPos at = BlockPos.of(entry.getLongKey());
                boolean alongX = joins(at.west()) && joins(at.east());
                entry.setValue(state.setValue(FenceBlock.WEST, alongX).setValue(FenceBlock.EAST, alongX)
                        .setValue(FenceBlock.NORTH, !alongX).setValue(FenceBlock.SOUTH, !alongX));
            }
        }
    }

    private boolean joins(BlockPos at) {
        BlockState state = blocks.get(at.asLong());
        return state != null && (state.is(fence.getBlock()) || state.is(log.getBlock()) || state.is(planks.getBlock()) || state.is(wall.getBlock()));
    }
}
