package com.deadlywildlife.entity.goal;

import com.deadlywildlife.entity.DeadlyAnimal;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** The shark swims around its victim before it bites, and again after a while. */
public final class CircleGoal extends Goal {
    private final DeadlyAnimal animal;
    private int left;
    private int nextTime;
    private double angle;

    public CircleGoal(DeadlyAnimal animal) {
        this.animal = animal;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = animal.getTarget();
        return target != null && target.isInWater() && animal.tickCount > nextTime && animal.distanceToSqr(target) < 200;
    }

    @Override
    public boolean canContinueToUse() {
        return left > 0 && animal.getTarget() != null && animal.getTarget().isInWater();
    }

    @Override
    public void start() {
        left = 80 + animal.getRandom().nextInt(60);
        LivingEntity target = animal.getTarget();
        angle = Math.atan2(animal.getZ() - target.getZ(), animal.getX() - target.getX());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = animal.getTarget();
        left--;
        angle += .045;
        double x = target.getX() + Math.cos(angle) * 6;
        double z = target.getZ() + Math.sin(angle) * 6;
        animal.getMoveControl().setWantedPosition(x, target.getY() - .8, z, 1);
        if (left % 10 == 0) {
            animal.getNavigation().moveTo(x, target.getY() - .8, z, 1);
        }
    }

    @Override
    public void stop() {
        nextTime = animal.tickCount + 160;
        animal.getNavigation().stop();
    }
}
