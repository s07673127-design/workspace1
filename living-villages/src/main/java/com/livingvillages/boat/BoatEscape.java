package com.livingvillages.boat;

import com.livingvillages.compat.McaBridge;
import com.livingvillages.config.VillageConfig;
import com.livingvillages.village.VillageData;
import java.util.List;
import java.util.WeakHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Lets villagers get out of boats. A ride stays a ride: while a player sits in the boat, while it moves, or while an
 * MCA villager was told to follow or stay, nothing happens and the clock starts again.
 */
public final class BoatEscape {
    /** Asked once per second and villager. */
    private static final int INTERVAL = 20;
    private static final int NO_BOARDING_TICKS = 900;
    private static final int SHORE = 6;
    private static final String NO_BOATS_UNTIL = "LivingVillagesNoBoatsUntil";

    private static final Map<Villager, Ride> RIDES = new WeakHashMap<>();

    private static final class Ride {
        private Boat boat;
        private Vec3 where;
        private int seconds;
    }

    private BoatEscape() {
    }

    public static void check(Villager villager, ServerLevel level) {
        if (!(villager.getVehicle() instanceof Boat boat) || !VillageConfig.BOAT_ESCAPE.get()) {
            RIDES.remove(villager);
            return;
        }
        Ride ride = RIDES.computeIfAbsent(villager, v -> new Ride());
        boolean moved = ride.boat != boat || ride.where.distanceToSqr(boat.position()) > 0.25;
        if (moved || boat.getPassengers().stream().anyMatch(Player.class::isInstance) || McaBridge.isUnderOrders(villager)
                || boat.isPassenger()) {
            ride.boat = boat;
            ride.where = boat.position();
            ride.seconds = 0;
            return;
        }
        ride.seconds += INTERVAL / 20;
        boolean leave = ride.seconds >= VillageConfig.BOAT_MAX_SECONDS.get()
                || ride.seconds >= VillageConfig.BOAT_REASON_SECONDS.get() && hasReason(villager, level);
        if (leave) {
            leave(villager, boat, level, ride);
        }
    }

    /** Home, work, the bell, any village, or simply somewhere to go. */
    private static boolean hasReason(Villager villager, ServerLevel level) {
        var brain = villager.getBrain();
        for (var memory : List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE, MemoryModuleType.MEETING_POINT)) {
            GlobalPos pos = brain.getMemory(memory).orElse(null);
            if (pos != null && pos.dimension() == level.dimension() && pos.pos().closerToCenterThan(villager.position(), 48.0)) {
                return true;
            }
        }
        return brain.getMemory(MemoryModuleType.WALK_TARGET).isPresent() || VillageData.get(level).at(villager.blockPosition(), 8) != null
                || level.isVillage(villager.blockPosition());
    }

    private static void leave(Villager villager, Boat boat, ServerLevel level, Ride ride) {
        BlockPos shore = shore(villager, boat, level);
        boolean afloat = !level.getFluidState(BlockPos.containing(boat.getX(), boat.getY() - 0.1, boat.getZ())).isEmpty();
        if (shore == null && afloat && ride.seconds < VillageConfig.BOAT_MAX_SECONDS.get() * 5L) {
            // Open water: wait until land is near rather than drown. Not forever, though.
            return;
        }
        RIDES.remove(villager);
        villager.getPersistentData().putLong(NO_BOATS_UNTIL, level.getGameTime() + NO_BOARDING_TICKS);
        villager.stopRiding();
        if (shore != null) {
            Vec3 step = DismountHelper.findSafeDismountLocation(villager.getType(), level, shore, true);
            if (step != null && step.distanceToSqr(boat.position()) < 2.6 * 2.6) {
                // One step onto the land right beside the boat, like any passenger getting off.
                villager.dismountTo(step.x, step.y, step.z);
            }
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(shore, 0.6F, 0));
        }
    }

    /** The closest dry place that a villager can stand on. */
    @Nullable
    private static BlockPos shore(Villager villager, Boat boat, ServerLevel level) {
        BlockPos center = boat.blockPosition();
        BlockPos best = null;
        double distance = Double.MAX_VALUE;
        AABB hull = boat.getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-SHORE, -2, -SHORE), center.offset(SHORE, 2, SHORE))) {
            double d = p.distToCenterSqr(boat.position());
            if (d >= distance || !level.isLoaded(p) || !level.getFluidState(p).isEmpty()) {
                continue;
            }
            Vec3 stand = DismountHelper.findSafeDismountLocation(villager.getType(), level, p, true);
            if (stand != null && !hull.intersects(villager.getType().getDimensions().makeBoundingBox(stand))
                    && level.getFluidState(BlockPos.containing(stand)).isEmpty()) {
                best = p.immutable();
                distance = d;
            }
        }
        return best;
    }

    /** Boats pull in everybody who touches them, so a villager who just got out would sit in it again at once. */
    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.isMounting() && !event.getLevel().isClientSide && event.getEntityMounting() instanceof Villager villager
                && event.getEntityBeingMounted() instanceof Boat boat
                && villager.getPersistentData().getLong(NO_BOATS_UNTIL) > event.getLevel().getGameTime()
                && boat.getPassengers().stream().noneMatch(Player.class::isInstance) && !McaBridge.isUnderOrders(villager)) {
            event.setCanceled(true);
        }
    }
}
