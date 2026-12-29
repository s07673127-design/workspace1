package com.enderguardian.world;

import com.enderguardian.EnderGuardian;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Remembers for every player in the End where they last stood safely and how they move. Not saved. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class SafeSpots {
    private static final int KEEP = 6;
    private static final int SEARCH = 24;

    private static final class Watch {
        private final Deque<BlockPos> spots = new ArrayDeque<>();
        private Vec3 last;
        private Vec3 velocity = Vec3.ZERO;
        private boolean falling;
        private long protectedUntil;
        private long shieldedUntil;
    }

    private static final Map<UUID, Watch> WATCHES = new HashMap<>();

    private SafeSpots() {
    }

    private static Watch watch(ServerPlayer player) {
        return WATCHES.computeIfAbsent(player.getUUID(), id -> new Watch());
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (player.level().dimension() != Level.END) {
            WATCHES.remove(player.getUUID());
            return;
        }
        Watch watch = watch(player);
        Vec3 moved = watch.last == null ? Vec3.ZERO : player.position().subtract(watch.last);
        watch.velocity = moved.lengthSqr() > 100.0 ? Vec3.ZERO : watch.velocity.lerp(moved, 0.5);
        watch.last = player.position();
        watch.falling = checkFall(player);
        if (player.tickCount % 20 == 0 && player.onGround() && !player.isPassenger()) {
            BlockPos here = player.blockPosition();
            if (isSafe(player.serverLevel(), here) && !here.equals(watch.spots.peekLast())) {
                watch.spots.addLast(here);
                if (watch.spots.size() > KEEP) {
                    watch.spots.removeFirst();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCHES.remove(event.getEntity().getUUID());
    }

    private static boolean checkFall(ServerPlayer player) {
        if (player.onGround() || player.isSpectator() || player.getAbilities().flying || player.isPassenger() || player.isInWater()) {
            return false;
        }
        int bottom = player.level().getMinBuildHeight();
        if (player.getY() < bottom) {
            return true;
        }
        if (player.isFallFlying() || player.fallDistance < 5.0F) {
            return false;
        }
        BlockPos.MutableBlockPos below = player.blockPosition().mutable();
        for (; below.getY() >= bottom; below.move(Direction.DOWN)) {
            if (!player.level().getBlockState(below).getCollisionShape(player.level(), below).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static boolean isFallingIntoVoid(ServerPlayer player) {
        Watch watch = WATCHES.get(player.getUUID());
        return watch != null && watch.falling;
    }

    public static Vec3 velocity(ServerPlayer player) {
        return watch(player).velocity;
    }

    /** Solid ground below, room for the body, nothing that burns, and no edge right beside it. */
    public static boolean isSafe(ServerLevel level, BlockPos feet) {
        BlockPos ground = feet.below();
        if (!level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP) || level.getBlockState(ground).is(Blocks.MAGMA_BLOCK)) {
            return false;
        }
        for (BlockPos room : new BlockPos[]{feet, feet.above()}) {
            if (!level.getBlockState(room).getCollisionShape(level, room).isEmpty() || !level.getFluidState(room).isEmpty()
                    || level.getBlockState(room).is(Blocks.FIRE) || level.getBlockState(room).is(Blocks.END_PORTAL)) {
                return false;
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = ground.relative(side);
            if (level.getBlockState(beside).getCollisionShape(level, beside).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** The oldest remembered place that is still safe, because the newest ones are close to the edge. */
    public static Vec3 lastSafe(ServerPlayer player) {
        for (BlockPos spot : watch(player).spots) {
            if (isSafe(player.serverLevel(), spot)) {
                return Vec3.atBottomCenterOf(spot);
            }
        }
        return search(player);
    }

    /** The place may have changed while she was on the way. */
    public static Vec3 confirm(ServerPlayer player, Vec3 place) {
        return isSafe(player.serverLevel(), BlockPos.containing(place)) ? place : lastSafe(player);
    }

    /** The same column, on top of whatever is there. Above the void the place itself. */
    public static Vec3 ground(ServerLevel level, Vec3 place) {
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(place));
        return top.getY() <= level.getMinBuildHeight() ? place : new Vec3(place.x, top.getY(), place.z);
    }

    private static Vec3 search(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos centre = player.blockPosition();
        for (int radius = 0; radius <= SEARCH; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == radius) {
                        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centre.offset(x, 0, z));
                        if (isSafe(level, top)) {
                            return Vec3.atBottomCenterOf(top);
                        }
                    }
                }
            }
        }
        return home(level);
    }

    /** The main island beside the fountain always has room. */
    public static Vec3 home(ServerLevel level) {
        BlockPos fountain = EndPodiumFeature.getLocation(BlockPos.ZERO);
        for (int distance = 12; distance < 40; distance++) {
            BlockPos place = fountain.offset(distance, 0, 0);
            level.getChunk(place);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place);
            if (isSafe(level, top)) {
                return Vec3.atBottomCenterOf(top);
            }
        }
        return Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fountain.offset(12, 0, 0)));
    }

    /** No damage at all for a moment after she put the player down. */
    public static void protect(ServerPlayer player, int ticks) {
        watch(player).protectedUntil = player.level().getGameTime() + ticks;
    }

    public static boolean isProtected(ServerPlayer player) {
        Watch watch = WATCHES.get(player.getUUID());
        return watch != null && watch.protectedUntil > player.level().getGameTime();
    }

    /** Her wings are around the player. */
    public static void shield(ServerPlayer player, int ticks) {
        watch(player).shieldedUntil = player.level().getGameTime() + ticks;
    }

    public static boolean isShielded(ServerPlayer player) {
        Watch watch = WATCHES.get(player.getUUID());
        return watch != null && watch.shieldedUntil > player.level().getGameTime();
    }
}
