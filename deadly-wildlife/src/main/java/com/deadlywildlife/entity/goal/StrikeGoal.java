package com.deadlywildlife.entity.goal;

import com.deadlywildlife.entity.DeadlyAnimal;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/** Runs to the target and bites or stings as often as the species does. */
public final class StrikeGoal extends MeleeAttackGoal {
    private final DeadlyAnimal animal;
    private int ready;

    public StrikeGoal(DeadlyAnimal animal) {
        super(animal, animal.species().flies() ? 1.2 : 1.15, true);
        this.animal = animal;
    }

    @Override
    public boolean canUse() {
        return !animal.isFleeing() && !animal.isRetreating() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return !animal.isFleeing() && !animal.isRetreating() && super.canContinueToUse();
    }

    @Override
    public void tick() {
        ready--;
        if (!animal.isHolding() && animal.getTarget() != null) {
            super.tick();
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target, double distance) {
        if (ready <= 0 && distance <= getAttackReachSqr(target)) {
            ready = animal.species().attackEvery;
            animal.swing(InteractionHand.MAIN_HAND);
            animal.doHurtTarget(target);
        }
    }

    @Override
    protected double getAttackReachSqr(LivingEntity target) {
        double reach = Math.max(1.35, animal.getBbWidth() * 1.1 + .5) + target.getBbWidth() / 2;
        return reach * reach;
    }
}
