package com.livingvillages.golem;

import com.livingvillages.config.VillageConfig;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;

/** What a toolsmith and a golem agree on: who is repaired, by whom, and when again. */
public final class GolemCare {
    private static final String NEXT = "LivingVillagesNextRepair";
    /** One ingot restores this much, as when a player does it. */
    public static final float PER_INGOT = 25.0F;

    private GolemCare() {
    }

    @Nullable
    public static IronGolem findDamaged(Villager smith, ServerLevel level) {
        double range = VillageConfig.GOLEM_REPAIR_RANGE.get();
        return level.getEntitiesOfClass(IronGolem.class, smith.getBoundingBox().inflate(range, 10.0, range), g -> needsRepair(g)
                        && goal(g) != null && goal(g).isFree()).stream()
                .min(Comparator.comparingDouble(smith::distanceToSqr)).orElse(null);
    }

    public static boolean needsRepair(IronGolem golem) {
        return golem.isAlive() && golem.getHealth() <= golem.getMaxHealth() * 0.85F && isPeaceful(golem)
                && golem.getPersistentData().getLong(NEXT) <= golem.level().getGameTime();
    }

    public static boolean isPeaceful(IronGolem golem) {
        return golem.getTarget() == null || !golem.getTarget().isAlive();
    }

    public static void repaired(IronGolem golem) {
        golem.getPersistentData().putLong(NEXT, golem.level().getGameTime() + VillageConfig.GOLEM_REPAIR_COOLDOWN.get() * 20L);
    }

    @Nullable
    public static HoldStillGoal goal(IronGolem golem) {
        return golem.goalSelector.getAvailableGoals().stream().map(w -> w.getGoal())
                .filter(HoldStillGoal.class::isInstance).map(HoldStillGoal.class::cast).findFirst().orElse(null);
    }
}
