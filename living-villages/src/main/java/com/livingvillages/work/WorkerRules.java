package com.livingvillages.work;

import com.livingvillages.compat.McaBridge;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;

/** When a villager may work for the village. Everything else in their life comes first. */
public final class WorkerRules {
    private static final int DAY_START = 500;
    private static final int DAY_END = 11500;
    public static final int SHIFT_START = 12000;
    public static final int SHIFT_CHANGE = 18000;
    public static final int SHIFT_END = 23500;

    private WorkerRules() {
    }

    public static boolean mayStart(Villager villager) {
        return mayGoOn(villager, false) && villager.onGround();
    }

    public static boolean mayGoOn(Villager villager, boolean nightWork) {
        if (!villager.isAlive() || villager.isBaby() || villager.isNoAi() || villager.isPassenger() || villager.isVehicle()
                || villager.isTrading() || !nightWork && villager.isSleeping()) {
            return false;
        }
        var brain = villager.getBrain();
        Activity activity = brain.getActiveNonCoreActivity().orElse(Activity.IDLE);
        boolean calm = activity == Activity.WORK || activity == Activity.IDLE || activity == Activity.MEET;
        if (!calm && !(nightWork && (activity == Activity.REST || activity == Activity.PANIC && !McaBridge.isMca(villager)))) {
            return false;
        }
        // An MCA guard with an enemy fights with MCA's own combat.
        return brain.getMemory(MemoryModuleType.INTERACTION_TARGET).filter(t -> t instanceof net.minecraft.world.entity.player.Player).isEmpty()
                && (!brain.checkMemory(MemoryModuleType.ATTACK_TARGET, net.minecraft.world.entity.ai.memory.MemoryStatus.VALUE_PRESENT))
                && !McaBridge.isBusy(villager);
    }

    public static long dayTime(ServerLevel level) {
        return level.getDayTime() % 24000L;
    }

    public static boolean isWorkingTime(ServerLevel level) {
        long t = dayTime(level);
        return level.dimensionType().hasFixedTime() || t >= DAY_START && t <= DAY_END;
    }

    public static boolean isPatrolTime(ServerLevel level) {
        long t = dayTime(level);
        return !level.dimensionType().hasFixedTime() && t >= SHIFT_START && t < SHIFT_END;
    }
}
