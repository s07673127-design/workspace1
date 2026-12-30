package com.livingvillages.work;

import com.livingvillages.compat.McaBridge;
import com.livingvillages.network.VillageNetwork;
import com.livingvillages.village.Village;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** One piece of work of one villager. Villagers always walk, using their own brain and pathfinding. */
public abstract class Job {
    protected static final float WALK = 0.5F;
    private static final int STUCK_TICKS = 160;

    protected final Role role;
    protected final Village village;
    protected final Villager worker;
    protected final ServerLevel level;
    protected int age;

    private boolean running;
    private Pose pose = Pose.NONE;
    @Nullable
    private BlockPos poseTarget;
    @Nullable
    private WalkTarget walk;
    @Nullable
    private BlockPos walkGoal;
    private double walkBest;
    private int walkIdle;

    protected Job(Role role, Village village, Villager worker) {
        this.role = role;
        this.village = village;
        this.worker = worker;
        this.level = (ServerLevel) worker.level();
    }

    public final Role role() {
        return role;
    }

    public final net.minecraft.network.chat.Component workerName() {
        return worker.getDisplayName();
    }

    public final boolean isRunning() {
        return running && worker.isAlive() && !worker.isRemoved();
    }

    public final Pose pose() {
        return pose;
    }

    @Nullable
    public final BlockPos poseTarget() {
        return poseTarget;
    }

    final void begin() {
        running = true;
        start();
    }

    final void end() {
        running = false;
        stop();
        stopWalking();
        HeldTool.restore(worker);
        setPose(Pose.NONE, null);
    }

    /** Runs every tick. False ends the job. */
    final boolean run() {
        age++;
        return tick();
    }

    protected void start() {
    }

    protected abstract boolean tick();

    protected void stop() {
    }

    /** Longest time one job may take, so nobody neglects their normal life. */
    protected int maxAge() {
        return 1800;
    }

    /** Guards stay awake and on duty when others go to bed. */
    protected boolean isNightWork() {
        return false;
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    protected final void hold(ItemStack tool) {
        HeldTool.give(worker, tool, false);
    }

    protected final void setPose(Pose next, @Nullable BlockPos target) {
        if (pose != next || !java.util.Objects.equals(poseTarget, target)) {
            pose = next;
            poseTarget = target;
            VillageNetwork.sendPose(worker, next, target);
        }
    }

    protected final void swing() {
        InteractionHand hand = McaBridge.toolHand(worker);
        worker.swing(hand, true);
    }

    protected enum Walk {
        ON_THE_WAY, ARRIVED, FAILED
    }

    /** Walks until the villager stands within the given distances of the position. */
    protected final Walk walkTo(BlockPos goal, double across, double up) {
        return walkTo(goal, across, up, WALK);
    }

    protected final Walk walkTo(BlockPos goal, double across, double up, float speed) {
        double dx = goal.getX() + 0.5 - worker.getX();
        double dz = goal.getZ() + 0.5 - worker.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        double dy = Math.abs(goal.getY() - worker.getY());
        if (flat <= across && dy <= up) {
            stopWalking();
            return Walk.ARRIVED;
        }
        if (!goal.equals(walkGoal)) {
            walkGoal = goal.immutable();
            walk = new WalkTarget(walkGoal, speed, Math.max(0, (int) across - 1));
            walkBest = Double.MAX_VALUE;
            walkIdle = 0;
        }
        double distance = flat + dy;
        if (distance < walkBest - 0.5) {
            walkBest = distance;
            walkIdle = 0;
        } else if (++walkIdle > STUCK_TICKS) {
            stopWalking();
            return Walk.FAILED;
        }
        var brain = worker.getBrain();
        // The brain clears the memory when a path ends or fails; other behaviours may want to go elsewhere.
        if (brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null) != walk) {
            brain.setMemory(MemoryModuleType.WALK_TARGET, walk);
        }
        return Walk.ON_THE_WAY;
    }

    protected final void stopWalking() {
        if (walk != null && worker.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null) == walk) {
            worker.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }
        walk = null;
        walkGoal = null;
    }

    /** Stands still and looks at the work. */
    protected final void standAt(BlockPos target) {
        stand();
        worker.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(target));
        turn(Vec3.atCenterOf(target));
    }

    protected final void standAt(LivingEntity target) {
        stand();
        worker.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
        turn(target.position());
    }

    private void stand() {
        worker.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        worker.getNavigation().stop();
    }

    private void turn(Vec3 target) {
        double dx = target.x - worker.getX();
        double dz = target.z - worker.getZ();
        if (dx * dx + dz * dz > 0.04) {
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float now = net.minecraft.util.Mth.approachDegrees(worker.getYRot(), yaw, 20.0F);
            worker.setYRot(now);
            worker.yBodyRot = now;
        }
    }
}
