package com.livingvillages.golem;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;

/** A golem that is being repaired waits for the smith and looks at them. */
public final class HoldStillGoal extends Goal {
    private static final double NEAR = 10.0;

    private final IronGolem golem;
    @Nullable
    private Villager smith;

    public HoldStillGoal(IronGolem golem) {
        this.golem = golem;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public boolean isFree() {
        return smith == null || !smith.isAlive();
    }

    public void setSmith(@Nullable Villager smith) {
        this.smith = smith;
    }

    @Override
    public boolean canUse() {
        return smith != null && smith.isAlive() && GolemCare.isPeaceful(golem) && golem.distanceToSqr(smith) < NEAR * NEAR;
    }

    @Override
    public void start() {
        golem.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (smith != null) {
            golem.getNavigation().stop();
            golem.getLookControl().setLookAt(smith, 10.0F, 30.0F);
        }
    }
}
