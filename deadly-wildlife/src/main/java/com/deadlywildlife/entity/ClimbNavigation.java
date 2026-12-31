package com.deadlywildlife.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

/** Goes straight on up a wall when the path ends below the goal, like the vanilla spider, but really stands still after stop(). */
final class ClimbNavigation extends GroundPathNavigation {
    @Nullable private BlockPos goal;

    ClimbNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    public Path createPath(BlockPos pos, int accuracy) {
        goal = pos;
        return super.createPath(pos, accuracy);
    }

    @Override
    public Path createPath(Entity entity, int accuracy) {
        goal = entity.blockPosition();
        return super.createPath(entity, accuracy);
    }

    @Override
    public boolean moveTo(Entity entity, double speed) {
        Path way = createPath(entity, 0);
        if (way != null) {
            return moveTo(way, speed);
        }
        goal = entity.blockPosition();
        speedModifier = speed;
        return true;
    }

    @Override
    public void stop() {
        super.stop();
        goal = null;
    }

    @Override
    public void tick() {
        if (!isDone()) {
            super.tick();
        } else if (goal != null) {
            if (goal.closerToCenterThan(mob.position(), Math.max(1, mob.getBbWidth()))
                    || mob.getY() > goal.getY() && BlockPos.containing(goal.getX(), mob.getY(), goal.getZ()).closerToCenterThan(mob.position(), Math.max(1, mob.getBbWidth()))) {
                goal = null;
            } else {
                mob.getMoveControl().setWantedPosition(goal.getX(), goal.getY(), goal.getZ(), speedModifier);
            }
        }
    }
}
