package com.livingvillages.work.jobs;

import com.livingvillages.config.VillageConfig;
import com.livingvillages.village.Damage;
import com.livingvillages.village.Finding;
import com.livingvillages.village.ModTags;
import com.livingvillages.village.Village;
import com.livingvillages.work.Role;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Fills creeper holes and repairs paths. */
public final class RoadJob extends PlacingJob {
    private boolean fromFinding;

    public RoadJob(Village village, Villager worker) {
        super(Role.ROAD_WORKER, village, worker);
    }

    public static boolean isMine(Damage d) {
        return d.kind() == Damage.Kind.GROUND && VillageConfig.HOLE_REPAIR.get()
                || d.kind() == Damage.Kind.ROAD && VillageConfig.ROAD_REPAIR.get();
    }

    @Override
    protected BlockPos next() {
        fromFinding = false;
        BlockPos pos = village.nextDamage(level, worker.blockPosition(), RoadJob::isMine, skipped);
        while (pos != null && !Restoring.canPlace(level, pos, village.damageAt(pos).state())) {
            skipped.add(pos.asLong());
            pos = village.nextDamage(level, worker.blockPosition(), RoadJob::isMine, skipped);
        }
        if (pos != null || !VillageConfig.ROAD_REPAIR.get()) {
            return pos;
        }
        fromFinding = true;
        do {
            pos = village.takeFinding(Finding.ROAD_GAP, worker.blockPosition(), 48.0);
        } while (pos != null && !isValid(pos));
        if (pos != null) {
            // A hole is filled from its bottom.
            BlockPos below = pos.below();
            while (level.getBlockState(below).canBeReplaced() && pos.getY() - below.getY() < 4) {
                below = below.below();
            }
            if (below.above().getY() < pos.getY()) {
                village.addDamage(pos, new Damage(Blocks.DIRT_PATH.defaultBlockState(), Damage.Kind.ROAD, 0L));
                for (BlockPos p = below.above(); p.getY() < pos.getY(); p = p.above()) {
                    village.addDamage(p, new Damage(Blocks.DIRT.defaultBlockState(), Damage.Kind.GROUND, 0L));
                }
                fromFinding = false;
                return below.above();
            }
        }
        return pos;
    }

    @Override
    protected boolean isValid(BlockPos pos) {
        if (!level.isLoaded(pos) || village.data().isPlayerBlock(pos)) {
            return false;
        }
        BlockState now = level.getBlockState(pos);
        if (fromFinding) {
            return !now.is(ModTags.ROADS) && (now.canBeReplaced() || now.is(ModTags.GROUND))
                    && level.getBlockState(pos.above()).canBeReplaced() && !village.data().isPlayerBlock(pos.above());
        }
        Damage d = village.damageAt(pos);
        return d != null && Restoring.canPlace(level, pos, d.state());
    }

    @Override
    protected ItemStack toolFor(BlockPos pos) {
        return new ItemStack(Items.IRON_SHOVEL);
    }

    @Override
    protected void strike(BlockPos pos) {
        level.playSound(null, pos, SoundEvents.GRAVEL_HIT, SoundSource.BLOCKS, 0.5F, 0.9F);
    }

    @Override
    protected void work(BlockPos pos) {
        if (fromFinding) {
            // Whatever grows on the new path has to go first.
            if (!level.getBlockState(pos.above()).isAir()) {
                level.destroyBlock(pos.above(), false, worker);
            }
            level.setBlockAndUpdate(pos, Blocks.DIRT_PATH.defaultBlockState());
            level.playSound(null, pos, SoundEvents.SHOVEL_FLATTEN, SoundSource.BLOCKS, 1.0F, 1.0F);
            return;
        }
        Damage d = village.damageAt(pos);
        Restoring.place(level, pos, d.state());
        village.forgetDamage(pos);
    }

    @Override
    protected int ticksPerBlock() {
        return 16;
    }

    @Override
    protected int maxBlocks() {
        return 48;
    }

    @Override
    protected boolean needsSpace() {
        return !fromFinding;
    }
}
