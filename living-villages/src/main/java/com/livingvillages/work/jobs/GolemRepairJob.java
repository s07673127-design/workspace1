package com.livingvillages.work.jobs;

import com.livingvillages.golem.GolemCare;
import com.livingvillages.golem.HoldStillGoal;
import com.livingvillages.village.Village;
import com.livingvillages.work.Job;
import com.livingvillages.work.Pose;
import com.livingvillages.work.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A toolsmith hammers iron ingots into a damaged golem. */
public final class GolemRepairJob extends Job {
    private static final int TICKS_PER_INGOT = 48;
    private static final int MAX_INGOTS = 3;
    /** The golem lifts its arm in thanks for this long. */
    private static final int THANKS = 40;

    private final IronGolem golem;
    private int effort;
    private int ingots;
    private int thanks;

    public GolemRepairJob(Village village, Villager worker, IronGolem golem) {
        super(Role.SMITH, village, worker);
        this.golem = golem;
    }

    public static boolean hasIron(Village village, Villager smith, ServerLevel level) {
        return smith.getInventory().countItem(Items.IRON_INGOT) > 0 || village.supplies().iron() > 0 || fromChest(smith, level, false);
    }

    /** The smith's bag, then chests beside the workstation, then the village's daily iron. */
    private boolean takeIron() {
        if (worker.getInventory().removeItemType(Items.IRON_INGOT, 1).getCount() > 0 || fromChest(worker, level, true)) {
            return true;
        }
        if (village.supplies().iron() > 0) {
            village.supplies().useIron();
            village.changed();
            return true;
        }
        return false;
    }

    private static boolean fromChest(Villager smith, ServerLevel level, boolean take) {
        GlobalPos job = smith.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElse(null);
        if (job == null || job.dimension() != level.dimension() || !level.isLoaded(job.pos())) {
            return false;
        }
        for (BlockPos p : BlockPos.betweenClosed(job.pos().offset(-2, -1, -2), job.pos().offset(2, 1, 2))) {
            // An unopened loot chest is left for the player who finds it.
            if (level.getBlockEntity(p) instanceof Container chest && !isUnopened(level, p) && chest.countItem(Items.IRON_INGOT) > 0) {
                if (take) {
                    for (int i = 0; i < chest.getContainerSize(); i++) {
                        if (chest.getItem(i).is(Items.IRON_INGOT)) {
                            chest.removeItem(i, 1);
                            chest.setChanged();
                            break;
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }

    private static boolean isUnopened(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) != null && level.getBlockEntity(pos).saveWithoutMetadata().contains("LootTable");
    }

    @Override
    protected void start() {
        hold(new ItemStack(Items.IRON_INGOT));
        HoldStillGoal goal = GolemCare.goal(golem);
        if (goal != null) {
            goal.setSmith(worker);
        }
    }

    @Override
    protected int maxAge() {
        return 1200;
    }

    @Override
    protected boolean tick() {
        if (!golem.isAlive() || !GolemCare.isPeaceful(golem)) {
            return false;
        }
        if (thanks > 0) {
            standAt(golem);
            return --thanks > 0;
        }
        if (effort == 0 || worker.distanceToSqr(golem) > 20.0) {
            effort = 0;
            Walk walk = walkTo(golem.blockPosition(), 2.6, 2.5);
            if (walk != Walk.ARRIVED) {
                setPose(Pose.NONE, null);
                return walk != Walk.FAILED;
            }
        }
        standAt(golem);
        setPose(Pose.WORK, null);
        if (effort % 12 == 0) {
            swing();
            level.playSound(null, golem, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.35F, 1.4F + worker.getRandom().nextFloat() * 0.2F);
            double x = (golem.getX() * 2 + worker.getX()) / 3;
            double z = (golem.getZ() * 2 + worker.getZ()) / 3;
            level.sendParticles(ParticleTypes.CRIT, x, golem.getY() + 1.3, z, 8, 0.2, 0.25, 0.2, 0.15);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.IRON_INGOT)), x, golem.getY() + 1.3, z,
                    3, 0.15, 0.2, 0.15, 0.05);
        }
        if (++effort < TICKS_PER_INGOT) {
            return true;
        }
        effort = 1;
        if (!takeIron()) {
            return finish();
        }
        ingots++;
        golem.heal(GolemCare.PER_INGOT);
        golem.playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, golem.getX(), golem.getY() + 1.6, golem.getZ(), 10, 0.7, 0.7, 0.7, 0.0);
        return ingots < MAX_INGOTS && golem.getHealth() < golem.getMaxHealth() || finish();
    }

    private boolean finish() {
        GolemCare.repaired(golem);
        if (ingots == 0) {
            return false;
        }
        setPose(Pose.NONE, null);
        golem.offerFlower(true);
        thanks = THANKS;
        return true;
    }

    @Override
    protected void stop() {
        HoldStillGoal goal = GolemCare.goal(golem);
        if (goal != null) {
            goal.setSmith(null);
        }
        if (thanks > 0 || ingots > 0) {
            GolemCare.repaired(golem);
            golem.offerFlower(false);
        }
    }
}
