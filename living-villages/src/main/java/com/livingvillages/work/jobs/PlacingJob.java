package com.livingvillages.work.jobs;

import com.livingvillages.village.Village;
import com.livingvillages.work.Job;
import com.livingvillages.work.Pose;
import com.livingvillages.work.Role;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Work on one block after another: choose, walk there, swing the tool a few times, do it. */
abstract class PlacingJob extends Job {
    protected final LongOpenHashSet skipped = new LongOpenHashSet();
    @Nullable
    private BlockPos target;
    private ItemStack held = ItemStack.EMPTY;
    private int effort;
    private int done;
    private int failures;
    private int crowded;

    PlacingJob(Role role, Village village, Villager worker) {
        super(role, village, worker);
    }

    /** The next block, or null when there is nothing more nearby. */
    @Nullable
    protected abstract BlockPos next();

    /** Still worth doing? Asked again right before the work, because the world changes. */
    protected abstract boolean isValid(BlockPos pos);

    protected abstract ItemStack toolFor(BlockPos pos);

    protected abstract void work(BlockPos pos);

    protected abstract int ticksPerBlock();

    protected abstract int maxBlocks();

    /** A strike of the tool, for sounds and particles. */
    protected void strike(BlockPos pos) {
    }

    protected double reachUp() {
        return 4.0;
    }

    protected void unreachable(BlockPos pos) {
    }

    /** True when a solid block appears at the target, so the worker must not stand in it. */
    protected boolean needsSpace() {
        return false;
    }

    /**
     * True when nobody stands where the block goes. Villagers there step aside, or, in a narrow hole, hop up so that the
     * block lands under their feet. That way nobody is ever walled in while a hole is filled.
     */
    private boolean makeSpace(BlockPos pos) {
        boolean free = true;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).deflate(0.01), LivingEntity::isAlive)) {
            free = false;
            if (e instanceof Villager) {
                double dx = e.getX() - pos.getX() - 0.5;
                double dz = e.getZ() - pos.getZ() - 0.5;
                double length = Math.max(0.05, Math.sqrt(dx * dx + dz * dz));
                double up = crowded > 15 && e.onGround() ? 0.45 : e.getDeltaMovement().y;
                e.setDeltaMovement(crowded > 15 ? 0.0 : dx / length * 0.12 + 0.005, up, crowded > 15 ? 0.0 : dz / length * 0.12);
                e.hasImpulse = true;
            }
        }
        return free;
    }

    @Override
    protected boolean tick() {
        if (target == null) {
            if (done >= maxBlocks() || failures >= 3) {
                return false;
            }
            target = next();
            if (target == null) {
                return false;
            }
            effort = 0;
            ItemStack tool = toolFor(target);
            if (!ItemStack.isSameItem(tool, held)) {
                held = tool;
                hold(tool);
            }
        }
        if (!isValid(target)) {
            target = null;
            return true;
        }
        if (effort == 0) {
            switch (walkTo(target, 2.6, reachUp())) {
                case ON_THE_WAY -> {
                    setPose(Pose.NONE, null);
                    return true;
                }
                case FAILED -> {
                    skipped.add(target.asLong());
                    unreachable(target);
                    failures++;
                    target = null;
                    return true;
                }
                case ARRIVED -> setPose(Pose.WORK, null);
            }
        }
        standAt(target);
        if (effort % 8 == 0) {
            swing();
            strike(target);
        }
        if (++effort >= ticksPerBlock()) {
            if (needsSpace() && !makeSpace(target)) {
                if (++crowded > 100) {
                    skipped.add(target.asLong());
                    unreachable(target);
                    crowded = 0;
                    failures++;
                    target = null;
                }
                return true;
            }
            crowded = 0;
            work(target);
            done++;
            target = null;
        }
        return true;
    }
}
