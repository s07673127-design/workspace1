package com.mcatogether;

import com.google.common.collect.Sets;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** The way of one villager to a place where they can go to the toilet: where that is, and how to get there. Also the base of the way to a table. */
public class Errand {
    static final int FAR = 48;
    private static final int HIGH = 12;
    private static final double SPEED = 0.6;
    private static final int TRIES = 4;

    final Act act;
    final Set<BlockPos> useless = new HashSet<>();
    private final List<BlockPos> doors = new ArrayList<>();
    /** Where to stand, and the toilet in front of which that is. */
    @Nullable
    BlockPos goal;
    @Nullable
    BlockPos toilet;
    private int left;
    private int age;
    private int stuck;
    private int tries;
    private Vec3 before = Vec3.ZERO;

    Errand(Act act) {
        this.act = act;
    }

    // Where

    /** @return false if there is nothing at all */
    boolean choose(VillagerEntityMCA npc) {
        tries++;
        toilet = null;
        Path path = tries > TRIES ? null : find(npc);
        // Nowhere else: without a toilet and without water they hold it.
        if (path == null) {
            return false;
        }
        goal = path.getTarget();
        left = 200 + path.getNodeCount() * 20;
        stuck = 0;
        before = npc.position();
        npc.getNavigation().moveTo(path, SPEED);
        return true;
    }

    @Nullable
    protected Path find(VillagerEntityMCA npc) {
        Path path = toilets(npc);
        if (path == null) {
            toilet = null;
            path = shores(npc);
        }
        return path;
    }

    void there(VillagerEntityMCA npc) {
        Scenes.start(scene(npc));
    }

    void lost(VillagerEntityMCA npc) {
        Everyday.later(npc, act);
    }

    /** One path to the nearest of them that can really be reached; not through water. */
    @Nullable
    static Path reach(VillagerEntityMCA npc, Collection<BlockPos> places) {
        if (places.isEmpty()) {
            return null;
        }
        float water = npc.getPathfindingMalus(BlockPathTypes.WATER);
        if (!npc.isInWater()) {
            npc.setPathfindingMalus(BlockPathTypes.WATER, -1);
        }
        try {
            Path path = npc.getNavigation().createPath(Sets.newHashSet(places), 0);
            return path != null && path.canReach() ? path : null;
        } finally {
            npc.setPathfindingMalus(BlockPathTypes.WATER, water);
        }
    }

    @Nullable
    private Path toilets(VillagerEntityMCA npc) {
        ServerLevel level = Mca.level(npc);
        List<BlockPos> blocks = blocks(npc, 24, state -> state.is(Toilet.TOILETS), pos -> level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty());
        List<BlockPos> fronts = new ArrayList<>();
        for (BlockPos pos : blocks) {
            if (fronts.size() >= 12) {
                break;
            }
            if (!Everyday.isTaken(npc, pos)) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    if (isFirm(level, pos.relative(side)) && !useless.contains(pos.relative(side))) {
                        fronts.add(pos.relative(side));
                    }
                }
            }
        }
        Path path = reach(npc, fronts);
        if (path != null) {
            for (BlockPos pos : blocks) {
                if (pos.distManhattan(path.getTarget()) == 1 && !Everyday.isTaken(npc, pos)) {
                    toilet = pos;
                }
            }
        }
        return path;
    }

    /** Dry ground exactly one block away from water. Not only the nearest water is tried: it may be behind a fence or down in a cave. */
    @Nullable
    private Path shores(VillagerEntityMCA npc) {
        ServerLevel level = Mca.level(npc);
        List<BlockPos> places = new ArrayList<>();
        List<BlockPos> seen = new ArrayList<>();
        int looked = 0;
        for (BlockPos water : blocks(npc, FAR, state -> state.getFluidState().is(FluidTags.WATER), pos -> isSurface(level, pos))) {
            BlockPos best = null;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int up = 1; up >= 0; up--) {
                    BlockPos pos = water.relative(side).above(up);
                    // On bare ground something can be left behind, in high grass not.
                    if (isFirm(level, pos) && (best == null || level.isEmptyBlock(pos) && !level.isEmptyBlock(best)) && isFine(npc, pos)) {
                        best = pos;
                    }
                }
            }
            BlockPos place = best;
            if (place == null || seen.stream().anyMatch(other -> other.closerThan(place, 3))) {
                continue;
            }
            seen.add(place);
            places.add(place);
            if (places.size() >= 8) {
                Path path = reach(npc, places);
                if (path != null || ++looked >= 4) {
                    return path;
                }
                places.clear();
            }
        }
        return reach(npc, places);
    }

    /** Whether there is water right beside or right below beside it. */
    public static boolean isAtWater(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER) || level.getFluidState(pos.relative(side).below()).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    /** Nearest first. Parts of the world without such a block are left out at once, so a wide search costs next to nothing. */
    static List<BlockPos> blocks(VillagerEntityMCA npc, int far, Predicate<BlockState> what, Predicate<BlockPos> where) {
        ServerLevel level = Mca.level(npc);
        BlockPos middle = npc.blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        List<BlockPos> found = new ArrayList<>();
        int low = Math.max(level.getMinBuildHeight(), middle.getY() - HIGH);
        int high = Math.min(level.getMaxBuildHeight() - 1, middle.getY() + HIGH);
        for (int cx = middle.getX() - far >> 4; cx <= middle.getX() + far >> 4; cx++) {
            for (int cz = middle.getZ() - far >> 4; cz <= middle.getZ() + far >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int cy = low >> 4; cy <= high >> 4; cy++) {
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(cy));
                    if (section.hasOnlyAir() || !section.maybeHas(what)) {
                        continue;
                    }
                    int x0 = SectionPos.sectionToBlockCoord(cx);
                    int y0 = SectionPos.sectionToBlockCoord(cy);
                    int z0 = SectionPos.sectionToBlockCoord(cz);
                    for (int y = Math.max(low, y0); y <= Math.min(high, y0 + 15); y++) {
                        for (int x = Math.max(middle.getX() - far, x0); x <= Math.min(middle.getX() + far, x0 + 15); x++) {
                            for (int z = Math.max(middle.getZ() - far, z0); z <= Math.min(middle.getZ() + far, z0 + 15); z++) {
                                if (what.test(section.getBlockState(x & 15, y & 15, z & 15)) && where.test(pos.set(x, y, z))) {
                                    found.add(pos.immutable());
                                }
                            }
                        }
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(middle::distSqr));
        return found;
    }

    private static boolean isSurface(ServerLevel level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return above.getFluidState().isEmpty() && !above.isSolidRender(level, pos.above());
    }

    /** Nobody else is there, and it was not already tried in vain. */
    private boolean isFine(VillagerEntityMCA npc, BlockPos pos) {
        return useless.stream().noneMatch(other -> other.closerThan(pos, 3)) && !Everyday.isTaken(npc, pos)
                && npc.level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(3), other -> other != npc).isEmpty();
    }

    /** Room for a figure on level ground. Grass, flowers and thin snow are no obstacle. */
    static boolean isFirm(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockState ground = level.getBlockState(pos.below());
        BlockPos above = pos.above();
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !state.is(Blocks.POWDER_SNOW)
                && level.getBlockState(above).getCollisionShape(level, above).isEmpty() && level.getFluidState(above).isEmpty()
                && !(ground.getBlock() instanceof FarmBlock) && !ground.is(BlockTags.LEAVES) && !state.is(BlockTags.CROPS)
                && (ground.isFaceSturdy(level, pos.below(), Direction.UP) || ground.is(Blocks.DIRT_PATH))
                && isGround(WalkNodeEvaluator.getBlockPathTypeStatic(level, pos.mutable()));
    }

    private static boolean isGround(BlockPathTypes type) {
        return type == BlockPathTypes.WALKABLE || type == BlockPathTypes.WATER_BORDER;
    }

    /** Exactly on the ground in the middle of the block, so that nobody floats above an edge. */
    public static Vec3 ground(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        double top = level.getBlockState(below).getCollisionShape(level, below).max(Direction.Axis.Y, 0.5, 0.5);
        return new Vec3(pos.getX() + 0.5, below.getY() + (top > 0 && top <= 1 ? top : 1), pos.getZ() + 0.5);
    }

    // How

    enum Step {WALKS, THERE, LOST}

    Step tick(VillagerEntityMCA npc) {
        Mca.hold(npc, false);
        var navigation = npc.getNavigation();
        age++;
        if (goal == null) {
            // Nobody can plan a way while they jump or fall.
            return !npc.onGround() && !npc.isInWater() && age < 100 || choose(npc) ? Step.WALKS : Step.LOST;
        }
        doors(npc, navigation.getPath());
        Vec3 place = Vec3.atBottomCenterOf(goal);
        Vec3 way = place.subtract(npc.position());
        if (npc.onGround() && !npc.isInWater() && way.horizontalDistance() < 0.9 && Math.abs(way.y) < 0.8) {
            return Step.THERE;
        }
        if (--left <= 0) {
            return next(npc);
        }
        if (age % 20 == 0) {
            if (npc.position().distanceTo(before) < 0.35) {
                stuck++;
                if (stuck >= 2 && npc.onGround()) {
                    // Over the edge that holds them, or past whoever stands in the way.
                    Vec3 side = Vec3.directionFromRotation(0, npc.getYRot() + (stuck % 2 == 0 ? 60 : -60)).scale(0.18);
                    npc.setDeltaMovement(npc.getDeltaMovement().add(side.x, 0, side.z));
                    npc.getJumpControl().jump();
                }
                if (stuck >= 6) {
                    return next(npc);
                }
            } else {
                stuck = 0;
            }
            before = npc.position();
        }
        if (navigation.isDone() && (npc.onGround() || npc.isInWater()) || age % 40 == 0 && npc.onGround()) {
            Path path = reach(npc, List.of(goal));
            if (path == null && way.horizontalDistance() > 1.5) {
                return next(npc); // somebody has built a wall in the meantime
            }
            if (path != null) {
                navigation.moveTo(path, SPEED);
            } else {
                npc.getMoveControl().setWantedPosition(place.x, place.y, place.z, SPEED);
            }
        }
        return Step.WALKS;
    }

    private Step next(VillagerEntityMCA npc) {
        useless.add(goal);
        return tries <= TRIES && choose(npc) ? Step.WALKS : Step.LOST;
    }

    /** Villagers open doors with their own thoughts, and those rest on this way. */
    private void doors(VillagerEntityMCA npc, @Nullable Path path) {
        ServerLevel level = Mca.level(npc);
        if (path != null && !path.isDone()) {
            for (int i = Math.max(0, path.getNextNodeIndex() - 1); i <= Math.min(path.getNodeCount() - 1, path.getNextNodeIndex() + 1); i++) {
                BlockPos pos = path.getNodePos(i);
                BlockState state = level.getBlockState(pos);
                if (state.is(BlockTags.WOODEN_DOORS) && state.getBlock() instanceof DoorBlock door && !door.isOpen(state) && pos.closerToCenterThan(npc.position(), 2)) {
                    door.setOpen(npc, level, state, pos, true);
                    doors.add(pos);
                }
            }
        }
        close(npc, false);
    }

    /** Only those that they have opened, and not into anybody's face. */
    void close(VillagerEntityMCA npc, boolean all) {
        ServerLevel level = Mca.level(npc);
        doors.removeIf(pos -> {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock door) || !door.isOpen(state)) {
                return true;
            }
            if (!all && pos.closerToCenterThan(npc.position(), 2)
                    || !level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(pos)).isEmpty()) {
                return all;
            }
            door.setOpen(npc, level, state, pos, false);
            return true;
        });
    }

    // Then

    Scene scene(VillagerEntityMCA npc) {
        ServerLevel level = Mca.level(npc);
        Vec3 at = ground(level, goal);
        boolean stands = act == Act.PEE && npc.getGenetics().getGender() != forge.net.conczin.mca.entity.ai.relationship.Gender.FEMALE;
        int how = stands ? Toilet.STANDS : Toilet.SQUATS;
        float yaw;
        if (toilet != null && level.getBlockState(toilet).is(Toilet.TOILETS)) {
            Vec3 middle = new Vec3(toilet.getX() + 0.5, at.y, toilet.getZ() + 0.5);
            Vec3 out = at.subtract(middle);
            if (stands) {
                yaw = yaw(out.scale(-1));
            } else {
                // On the front edge, with both feet on the ground before it.
                how = Toilet.ON_TOILET;
                yaw = yaw(out);
                at = middle.add(out.normalize().scale(0.3));
            }
        } else {
            int detail = Toilet.detail(npc, act, how);
            return new Scene(act, null, npc, at, at, 0, free(npc, at, detail), detail);
        }
        return new Scene(act, null, npc, at, at, 0, yaw, Toilet.detail(npc, act, how));
    }

    private static float yaw(Vec3 way) {
        return (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
    }

    /** The way they look anyway, unless there is a wall, a hole, water or somebody. */
    private static float free(VillagerEntityMCA npc, Vec3 at, int detail) {
        for (int i = 0; i < 8; i++) {
            float yaw = npc.yBodyRot + (i % 2 == 0 ? 45 : -45) * ((i + 1) / 2);
            Stream stream = Stream.trace(npc, at, yaw, detail, 1, npc.getRawScaleFactor());
            boolean flat = stream.hit() != null && stream.hit().getDirection() == Direction.UP && Math.abs(stream.end().y - at.y) < 0.4
                    && npc.level().getFluidState(stream.hit().getBlockPos()).isEmpty();
            Vec3 ahead = at.add(Vec3.directionFromRotation(0, yaw));
            Vec3 back = at.add(Vec3.directionFromRotation(0, yaw).scale(-0.6)).add(0, 0.5, 0);
            if (flat && npc.level().getBlockState(BlockPos.containing(back)).getCollisionShape(npc.level(), BlockPos.containing(back)).isEmpty()
                    && npc.level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(ahead, ahead.add(0, 1, 0)).inflate(0.7), other -> other != npc).isEmpty()) {
                return yaw;
            }
        }
        return npc.yBodyRot;
    }
}
