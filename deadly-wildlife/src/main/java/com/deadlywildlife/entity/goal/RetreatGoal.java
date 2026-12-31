package com.deadlywildlife.entity.goal;

import com.deadlywildlife.entity.DeadlyAnimal;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** After a hit the eagle climbs again and comes back for the next dive. */
public final class RetreatGoal extends Goal {
    private final DeadlyAnimal animal;

    public RetreatGoal(DeadlyAnimal animal) {
        this.animal = animal;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return animal.isRetreating();
    }

    @Override
    public void start() {
        LivingEntity target = animal.getTarget();
        Vec3 from = target == null ? animal.position().subtract(animal.getLookAngle()) : target.position();
        Vec3 away = animal.position().subtract(from).multiply(1, 0, 1).add(animal.getLookAngle().multiply(1, 0, 1)).normalize().scale(7);
        animal.getNavigation().stop();
        animal.getMoveControl().setWantedPosition(animal.getX() + away.x, animal.getY() + 7, animal.getZ() + away.z, 1.4);
    }

    @Override
    public void tick() {
        animal.setDeltaMovement(animal.getDeltaMovement().add(0, .04, 0));
    }
}
