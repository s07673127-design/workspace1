package com.livingvillages.golem;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class GolemEvents {
    private static final String IGNORED = "LivingVillagesIgnored";
    private static final String IGNORED_UNTIL = "LivingVillagesIgnoredUntil";
    private static final int IGNORE_TICKS = 300;

    private GolemEvents() {
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof IronGolem golem && GolemCare.goal(golem) == null) {
            // Goals are added, never removed, so changes of other mods to golems stay.
            golem.goalSelector.addGoal(0, new PillarGoal(golem));
            golem.goalSelector.addGoal(1, new HoldStillGoal(golem));
        }
    }

    /** After a long and hopeless chase the golem leaves that enemy alone for a while, unless it is hit again. */
    static void ignore(IronGolem golem, LivingEntity enemy) {
        golem.getPersistentData().putUUID(IGNORED, enemy.getUUID());
        golem.getPersistentData().putLong(IGNORED_UNTIL, golem.level().getGameTime() + IGNORE_TICKS);
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewTarget();
        if (target != null && event.getEntity() instanceof IronGolem golem && golem.getPersistentData().hasUUID(IGNORED)
                && golem.getPersistentData().getUUID(IGNORED).equals(target.getUUID())
                && golem.level().getGameTime() < golem.getPersistentData().getLong(IGNORED_UNTIL)
                && target.getY() - golem.getY() > 2.0
                && (golem.getLastHurtByMob() != target || golem.tickCount - golem.getLastHurtByMobTimestamp() > 100)) {
            event.setCanceled(true);
        }
    }
}
