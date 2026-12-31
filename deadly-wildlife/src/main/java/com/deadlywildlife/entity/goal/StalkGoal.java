package com.deadlywildlife.entity.goal;

import com.deadlywildlife.entity.DeadlyAnimal;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Creeps up on the target from behind and stands still while it is looked at. Close enough, or stared at for too long, it attacks. */
public final class StalkGoal extends Goal {
    private final DeadlyAnimal animal;
    private int seen;
    private int left;
    private int pause;

    public StalkGoal(DeadlyAnimal animal) {
        this.animal = animal;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = animal.getTarget();
        return target != null && animal.tickCount > pause && animal.getLastHurtByMob() != target && animal.distanceToSqr(target) > 49;
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = animal.getTarget();
        return target != null && target.isAlive() && left > 0 && seen < 50 && animal.getLastHurtByMob() != target && animal.distanceToSqr(target) > 20;
    }

    @Override
    public void start() {
        seen = 0;
        left = 600;
        animal.state(DeadlyAnimal.SNEAK);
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
        left--;
        animal.getLookControl().setLookAt(target, 30, 30);
        Vec3 toMe = animal.getEyePosition().subtract(target.getEyePosition()).normalize();
        if (target.getViewVector(1).dot(toMe) > .82 && target.hasLineOfSight(animal)) {
            seen++;
            animal.getNavigation().stop();
        } else if (left % 10 == 0) {
            animal.getNavigation().moveTo(target, .75);
        }
    }

    @Override
    public void stop() {
        // The first bite still counts as coming out of the hiding place.
        pause = animal.tickCount + 400;
        animal.getNavigation().stop();
        if (animal.getTarget() == null) {
            animal.state(DeadlyAnimal.IDLE);
        } else {
            animal.say("warn");
        }
    }
}
