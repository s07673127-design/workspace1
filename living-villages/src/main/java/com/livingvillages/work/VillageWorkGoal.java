package com.livingvillages.work;

import com.livingvillages.config.VillageConfig;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;

/**
 * The single addition to a villager's AI. It is an ordinary goal with a low priority, so brains (vanilla or MCA) are
 * never rebuilt or changed, and goals of other mods such as MCA Expressions and MCA NPC Life interrupt it at any time.
 */
public final class VillageWorkGoal extends Goal {
    /** Lower than every goal of the MCA addons, which use 1 to 5. */
    public static final int PRIORITY = 7;

    private final Villager villager;
    private long nextTry;
    @Nullable
    private Job job;

    public VillageWorkGoal(Villager villager) {
        this.villager = villager;
        this.nextTry = villager.level().getGameTime() + 60 + villager.getRandom().nextInt(100);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Nullable
    public Job job() {
        return job;
    }

    @Override
    public boolean canUse() {
        long now = villager.level().getGameTime();
        if (now < nextTry) {
            return false;
        }
        nextTry = now + 30 + villager.getRandom().nextInt(30);
        if (!VillageConfig.WORKERS.get()) {
            return false;
        }
        job = JobOffice.find(villager);
        return job != null;
    }

    @Override
    public void start() {
        job.village.jobs().put(villager.getUUID(), job);
        job.begin();
    }

    @Override
    public boolean canContinueToUse() {
        return job != null && VillageConfig.WORKERS.get() && job.age < job.maxAge()
                && WorkerRules.mayGoOn(villager, job.isNightWork());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (job == null) {
            return;
        }
        if (villager.isSleeping()) {
            villager.stopSleeping();
            villager.getBrain().setMemory(MemoryModuleType.LAST_WOKEN, villager.level().getGameTime());
        }
        if (!job.run()) {
            finish();
        }
    }

    @Override
    public void stop() {
        finish();
    }

    private void finish() {
        if (job == null) {
            return;
        }
        Job done = job;
        job = null;
        done.end();
        done.village.jobs().remove(villager.getUUID(), done);
        int pause = done.role.urgent() ? 60 : VillageConfig.JOB_COOLDOWN.get() * 20;
        nextTry = villager.level().getGameTime() + pause + villager.getRandom().nextInt(40);
    }
}
