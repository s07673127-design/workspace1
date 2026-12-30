package com.livingvillages.golem;

import com.livingvillages.config.VillageConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An enemy on a pillar cannot be hit from below. Instead of pushing against the pillar, the golem looks for a place
 * from which its arms reach the enemy and that it can walk to. Without one it backs off, circles and keeps looking.
 */
public final class PillarGoal extends Goal {
    private static final double MIN_HEIGHT = 2.2;
    private static final double MAX_DISTANCE = 14.0;
    private static final int SEARCH = 6;
    private static final int PATHS_PER_SEARCH = 6;
    private static final int SEARCH_PAUSE = 40;
    private static final int GIVE_UP = 900;

    private final IronGolem golem;
    @Nullable
    private LivingEntity enemy;
    @Nullable
    private Vec3 spot;
    private boolean canHitFromSpot;
    private int seenHigh;
    private int age;
    private int nextSearch;
    private int nextHit;
    private int triedSpots;
    private double angle;

    public PillarGoal(IronGolem golem) {
        this.golem = golem;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = golem.getTarget();
        if (!VillageConfig.GOLEM_PILLARS.get() || target == null || !isOutOfReach(target)) {
            seenHigh = 0;
            return false;
        }
        // Somebody who only jumps is not on a pillar.
        if (++seenHigh < 10) {
            return false;
        }
        seenHigh = 0;
        // A stair or slope leads there: the normal attack is right.
        Path path = golem.getNavigation().createPath(target, 0);
        if (path != null && path.canReach()) {
            return false;
        }
        enemy = target;
        return true;
    }

    private boolean isOutOfReach(LivingEntity target) {
        double dx = target.getX() - golem.getX();
        double dz = target.getZ() - golem.getZ();
        return target.isAlive() && target.getY() - golem.getY() >= MIN_HEIGHT && dx * dx + dz * dz < MAX_DISTANCE * MAX_DISTANCE
                && !golem.isWithinMeleeAttackRange(target);
    }

    @Override
    public boolean canContinueToUse() {
        return VillageConfig.GOLEM_PILLARS.get() && enemy != null && enemy == golem.getTarget() && enemy.isAlive()
                && (enemy.getY() - golem.getY() >= MIN_HEIGHT || canHitFromSpot || !enemy.onGround());
    }

    @Override
    public void start() {
        age = 0;
        nextSearch = 0;
        nextHit = 0;
        triedSpots = 0;
        spot = null;
        canHitFromSpot = false;
        angle = Math.atan2(golem.getZ() - enemy.getZ(), golem.getX() - enemy.getX());
        golem.getNavigation().stop();
    }

    @Override
    public void stop() {
        enemy = null;
        spot = null;
        canHitFromSpot = false;
        golem.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        age++;
        nextHit--;
        golem.getLookControl().setLookAt(enemy, 30.0F, 30.0F);
        if (golem.isWithinMeleeAttackRange(enemy) && golem.getSensing().hasLineOfSight(enemy)) {
            if (nextHit <= 0) {
                nextHit = 20;
                golem.swing(InteractionHand.MAIN_HAND);
                golem.doHurtTarget(enemy);
            }
            return;
        }
        if (age > GIVE_UP) {
            GolemEvents.ignore(golem, enemy);
            golem.setTarget(null);
            return;
        }
        if (--nextSearch <= 0) {
            nextSearch = SEARCH_PAUSE;
            search();
        }
        if (spot != null && golem.getNavigation().isDone() && golem.position().distanceToSqr(spot) > 1.5) {
            golem.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0);
        }
    }

    private void search() {
        List<Vec3> spots = new ArrayList<>();
        BlockPos center = enemy.blockPosition();
        int low = Math.min(golem.blockPosition().getY(), center.getY()) - 1;
        for (BlockPos p : BlockPos.betweenClosed(center.getX() - SEARCH / 2, low, center.getZ() - SEARCH / 2,
                center.getX() + SEARCH / 2, center.getY() + 2, center.getZ() + SEARCH / 2)) {
            Vec3 stand = Vec3.atBottomCenterOf(p);
            // A little closer than the longest reach, as nobody stops exactly on the point.
            if (stand.distanceTo(enemy.position()) < 2.5 && canStand(p, stand)) {
                spots.add(stand);
            }
        }
        spots.sort(Comparator.comparingDouble(s -> s.distanceToSqr(golem.position())));
        int from = spots.isEmpty() ? 0 : triedSpots % spots.size();
        for (int i = 0; i < Math.min(PATHS_PER_SEARCH, spots.size()); i++) {
            Vec3 s = spots.get((from + i) % spots.size());
            Path path = golem.getNavigation().createPath(BlockPos.containing(s), 0);
            if (path != null && path.canReach()) {
                spot = s;
                canHitFromSpot = true;
                golem.getNavigation().moveTo(path, 1.0);
                return;
            }
        }
        triedSpots += PATHS_PER_SEARCH;
        canHitFromSpot = false;
        circle();
    }

    /** No way up right now: keep a distance instead of standing below, and look from another side next time. */
    private void circle() {
        spot = null;
        for (int i = 0; i < 8; i++) {
            angle += Math.PI / 4;
            double distance = 5.5 + golem.getRandom().nextDouble() * 2.0;
            BlockPos p = BlockPos.containing(enemy.getX() + Math.cos(angle) * distance, golem.getY(), enemy.getZ() + Math.sin(angle) * distance);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos q = p.above(dy);
                Vec3 stand = Vec3.atBottomCenterOf(q);
                if (canStand(q, stand)) {
                    Path path = golem.getNavigation().createPath(q, 0);
                    if (path != null && path.canReach()) {
                        spot = stand;
                        golem.getNavigation().moveTo(path, 0.9);
                        return;
                    }
                    break;
                }
            }
        }
    }

    private boolean canStand(BlockPos pos, Vec3 stand) {
        BlockPos below = pos.below();
        if (!golem.level().getBlockState(below).isFaceSturdy(golem.level(), below, Direction.UP)) {
            return false;
        }
        double half = golem.getBbWidth() / 2 - 0.05;
        AABB body = new AABB(stand.x - half, stand.y + 0.01, stand.z - half, stand.x + half, stand.y + Mth.ceil(golem.getBbHeight()) - 0.1, stand.z + half);
        return golem.level().noCollision(golem, body) && !golem.level().containsAnyLiquid(body);
    }
}
