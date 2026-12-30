package com.livingvillages.work.jobs;

import com.livingvillages.compat.McaBridge;
import com.livingvillages.config.VillageConfig;
import com.livingvillages.village.Finding;
import com.livingvillages.village.ModTags;
import com.livingvillages.village.Village;
import com.livingvillages.work.HeldTool;
import com.livingvillages.work.Job;
import com.livingvillages.work.Pose;
import com.livingvillages.work.Role;
import com.livingvillages.work.WorkerRules;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Walks the streets and borders of the village at night, lights dark places, and meets monsters. */
public final class PatrolJob extends Job {
    private static final double SIGHT = 14.0;
    private static final int GUARDS_PER_SHIFT = 2;

    private enum Phase {
        PATROL, TORCH, FIGHT, HOME
    }

    private final boolean lateShift;
    private Phase phase = Phase.PATROL;
    @Nullable
    private BlockPos goal;
    @Nullable
    private Mob enemy;
    private int pause;
    private int strike;
    private int placing;
    private boolean border;

    public PatrolJob(Village village, Villager worker) {
        super(Role.GUARD, village, worker);
        lateShift = WorkerRules.dayTime(level) >= WorkerRules.SHIFT_CHANGE;
    }

    /** Half of the guards take the evening, the other half the time after midnight. A single guard takes the evening. */
    public static boolean isOnShift(Villager guard, Village village, ServerLevel level) {
        boolean late = WorkerRules.dayTime(level) >= WorkerRules.SHIFT_CHANGE;
        long now = village.jobs().values().stream().filter(j -> j instanceof PatrolJob).count();
        return isLateGuard(guard) == late && now < GUARDS_PER_SHIFT;
    }

    private static boolean isLateGuard(Villager guard) {
        List<Villager> guards = ((ServerLevel) guard.level()).getEntitiesOfClass(Villager.class, guard.getBoundingBox().inflate(64.0),
                v -> !v.isBaby() && VillageConfig.employs(Role.GUARD,
                        net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(v.getVillagerData().getProfession())));
        guards.sort(Comparator.comparing(v -> v.getUUID()));
        return guards.indexOf(guard) % 2 == 1;
    }

    @Override
    protected boolean isNightWork() {
        return true;
    }

    @Override
    protected int maxAge() {
        return 14000;
    }

    @Override
    protected void start() {
        carryTorch();
    }

    /** MCA guards keep their weapon and carry the torch in the other hand. */
    private void carryTorch() {
        boolean armed = !worker.getItemInHand(McaBridge.toolHand(worker)).isEmpty() && McaBridge.isMca(worker);
        HeldTool.give(worker, new ItemStack(Items.TORCH), armed);
        setPose(Pose.TORCH, null);
    }

    private boolean shiftIsOver() {
        long t = WorkerRules.dayTime(level);
        return t < WorkerRules.SHIFT_START || t >= (lateShift ? WorkerRules.SHIFT_END : WorkerRules.SHIFT_CHANGE);
    }

    @Override
    protected boolean tick() {
        if (phase != Phase.HOME && (shiftIsOver() || !VillageConfig.PATROLS.get())) {
            phase = Phase.HOME;
            goal = null;
            carryTorch();
        }
        if (phase != Phase.FIGHT && age % 20 == 0) {
            lookForEnemies();
        }
        return switch (phase) {
            case PATROL -> patrol();
            case TORCH -> placeTorch();
            case FIGHT -> fight();
            case HOME -> goHome();
        };
    }

    // --- walking ------------------------------------------------------------------------------------------------

    private boolean patrol() {
        if (pause > 0) {
            pause--;
            if (pause % 20 == 0) {
                worker.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            }
            return true;
        }
        if (goal == null) {
            BlockPos dark = village.supplies().torches() > 0 ? village.takeFinding(Finding.DARK, worker.blockPosition(), 20.0) : null;
            if (dark != null) {
                goal = dark;
                placing = 0;
                phase = Phase.TORCH;
                return true;
            }
            goal = nextPoint();
            if (goal == null) {
                pause = 40;
                return true;
            }
        }
        if (walkTo(goal, 2.5, 3.0) != Walk.ON_THE_WAY) {
            goal = null;
            pause = 20 + worker.getRandom().nextInt(40);
        }
        return true;
    }

    /** Alternates between the streets (houses and workplaces) and the border of the village. */
    @Nullable
    private BlockPos nextPoint() {
        RandomSource random = worker.getRandom();
        border = !border;
        for (int i = 0; i < 8; i++) {
            BlockPos p;
            if (border || village.places().isEmpty()) {
                boolean side = random.nextBoolean();
                int x = side ? (random.nextBoolean() ? village.minX() : village.maxX()) : village.minX() + random.nextInt(village.maxX() - village.minX() + 1);
                int z = side ? village.minZ() + random.nextInt(village.maxZ() - village.minZ() + 1) : (random.nextBoolean() ? village.minZ() : village.maxZ());
                p = new BlockPos(x, 0, z);
            } else {
                p = village.places().get(random.nextInt(village.places().size())).offset(random.nextInt(9) - 4, 0, random.nextInt(9) - 4);
            }
            if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) {
                continue;
            }
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            // Roofs and water are no streets.
            if (level.getFluidState(surface.below()).isEmpty()
                    && (level.getBlockState(surface.below()).is(ModTags.GROUND) || level.getBlockState(surface.below()).is(ModTags.ROADS))) {
                return surface;
            }
        }
        return null;
    }

    private boolean goHome() {
        GlobalPos home = worker.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
        return home != null && home.dimension() == level.dimension() && walkTo(home.pos(), 2.5, 2.0) == Walk.ON_THE_WAY;
    }

    // --- light --------------------------------------------------------------------------------------------------

    private boolean placeTorch() {
        if (goal == null || !canLight(goal)) {
            goal = null;
            phase = Phase.PATROL;
            return true;
        }
        if (placing == 0) {
            switch (walkTo(goal, 2.4, 2.5)) {
                case ON_THE_WAY -> {
                    return true;
                }
                case FAILED -> {
                    goal = null;
                    phase = Phase.PATROL;
                    return true;
                }
                default -> {
                }
            }
        }
        standAt(goal);
        if (++placing < 15) {
            return true;
        }
        swing();
        level.setBlockAndUpdate(goal, Blocks.TORCH.defaultBlockState());
        level.playSound(null, goal, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
        village.supplies().useTorch();
        village.changed();
        goal = null;
        phase = Phase.PATROL;
        return true;
    }

    private boolean canLight(BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).isAir() && level.getBrightness(LightLayer.BLOCK, pos) <= 3
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && !level.getBlockState(pos.below()).is(BlockTags.CROPS) && !village.data().isPlayerArea(pos, 2);
    }

    // --- monsters -----------------------------------------------------------------------------------------------

    private void lookForEnemies() {
        Mob found = level.getEntitiesOfClass(Mob.class, worker.getBoundingBox().inflate(SIGHT, 6.0, SIGHT),
                        m -> m instanceof Enemy && m.isAlive() && !(m instanceof EnderMan) && worker.hasLineOfSight(m)).stream()
                .min(Comparator.comparingDouble(worker::distanceToSqr)).orElse(null);
        if (found == null) {
            return;
        }
        // The alarm: free golems nearby come to help, but they never go for creepers, as in the normal game.
        if (!(found instanceof Creeper)) {
            for (IronGolem golem : level.getEntitiesOfClass(IronGolem.class, worker.getBoundingBox().inflate(32.0, 10.0, 32.0))) {
                if (golem.getTarget() == null) {
                    golem.setTarget(found);
                }
            }
        }
        // MCA guards have MCA's own combat, which takes over by itself. Nobody runs into a creeper with a sword.
        if (McaBridge.isMca(worker) || found instanceof Creeper || worker.getHealth() < worker.getMaxHealth() * 0.4F) {
            return;
        }
        enemy = found;
        phase = Phase.FIGHT;
        strike = 0;
        hold(new ItemStack(Items.IRON_SWORD));
        setPose(Pose.WORK, null);
        level.playSound(null, worker, SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, worker.getVoicePitch() * 0.9F);
    }

    private boolean fight() {
        if (enemy == null || !enemy.isAlive() || worker.distanceToSqr(enemy) > 24.0 * 24.0
                || worker.getHealth() < worker.getMaxHealth() * 0.4F) {
            enemy = null;
            goal = null;
            phase = Phase.PATROL;
            carryTorch();
            return true;
        }
        if (strike > 0) {
            strike--;
        }
        double reach = 2.4;
        if (worker.distanceToSqr(enemy) <= reach * reach) {
            standAt(enemy);
            if (strike == 0) {
                strike = 20;
                swing();
                enemy.hurt(level.damageSources().mobAttack(worker), 6.0F);
            }
        } else if (walkTo(enemy.blockPosition(), 1.2, 1.0, 0.7F) == Walk.FAILED) {
            enemy = null;
        }
        return true;
    }
}
