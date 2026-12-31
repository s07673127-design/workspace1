package com.deadlywildlife.entity.goal;

import com.deadlywildlife.entity.DeadlyAnimal;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

/** Lies still for a long time, coiled up or half buried. */
public final class HideGoal extends Goal {
    private final DeadlyAnimal animal;
    private int left;

    public HideGoal(DeadlyAnimal animal) {
        this.animal = animal;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        int rare = animal.species().is("ambush") ? 40 : 300;
        return animal.getTarget() == null && !animal.isFleeing() && (animal.onGround() || animal.isInWater()) && animal.getRandom().nextInt(rare) == 0;
    }

    @Override
    public boolean canContinueToUse() {
        return left-- > 0 && animal.getTarget() == null && animal.isAmbushing();
    }

    @Override
    public void start() {
        left = 300 + animal.getRandom().nextInt(900);
        animal.getNavigation().stop();
        animal.ambushing(true);
    }

    @Override
    public void stop() {
        animal.ambushing(false);
    }
}
