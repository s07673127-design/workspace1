package com.deadlywildlife.entity.goal;

import com.deadlywildlife.entity.DeadlyAnimal;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** The buffalo lowers its horns, scrapes the ground and runs straight ahead. It cannot turn: step aside. */
public final class ChargeGoal extends Goal {
    private static final int WIND_UP = 22;
    private final DeadlyAnimal animal;
    private int time;
    private int pause;
    private Vec3 way = Vec3.ZERO;
    private boolean hit;

    public ChargeGoal(DeadlyAnimal animal) {
        this.animal = animal;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = animal.getTarget();
        if (target == null || --pause > 0 || !animal.onGround()) {
            return false;
        }
        double distance = animal.distanceTo(target);
        return distance > 4 && distance < 15 && animal.hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        return time < WIND_UP + 34 && !hit && animal.getTarget() != null && !(time > WIND_UP + 4 && animal.horizontalCollision);
    }

    @Override
    public void start() {
        time = 0;
        hit = false;
        animal.getNavigation().stop();
        animal.state(DeadlyAnimal.THREAT);
        animal.say("warn");
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = animal.getTarget();
        if (target == null) {
            return;
        }
        time++;
        if (time <= WIND_UP) {
            animal.getLookControl().setLookAt(target, 60, 30);
            way = target.position().subtract(animal.position()).multiply(1, 0, 1).normalize();
            return;
        }
        animal.state(DeadlyAnimal.CHARGE);
        Vec3 goal = animal.position().add(way.scale(4));
        animal.getMoveControl().setWantedPosition(goal.x, animal.getY(), goal.z, 2.1);
        for (LivingEntity other : animal.level().getEntitiesOfClass(LivingEntity.class, animal.getBoundingBox().inflate(.35),
                other -> other != animal && other.getType() != animal.getType() && other.isAlive())) {
            animal.doHurtTarget(other);
            hit |= other == target;
        }
    }

    @Override
    public void stop() {
        animal.state(DeadlyAnimal.IDLE);
        pause = 60;
    }
}
