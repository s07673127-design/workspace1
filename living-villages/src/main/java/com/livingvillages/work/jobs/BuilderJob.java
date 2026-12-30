package com.livingvillages.work.jobs;

import com.livingvillages.config.VillageConfig;
import com.livingvillages.village.Damage;
import com.livingvillages.village.Village;
import com.livingvillages.village.WallPlan;
import com.livingvillages.work.Role;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/** Repairs fences, walls and houses, and builds the village wall when nothing is broken. */
public final class BuilderJob extends PlacingJob {
    @Nullable
    private WallPlan.Piece piece;
    private boolean wall;

    public BuilderJob(Village village, Villager worker) {
        super(Role.BUILDER, village, worker);
    }

    public boolean isAtWall() {
        return wall && isRunning();
    }

    private static boolean isMine(Damage d) {
        return d.kind() == Damage.Kind.STRUCTURE && VillageConfig.STRUCTURE_REPAIR.get();
    }

    @Override
    protected BlockPos next() {
        piece = null;
        if (village.supplies().blocks() <= 0) {
            return null;
        }
        BlockPos pos = village.nextDamage(level, worker.blockPosition(), BuilderJob::isMine, skipped);
        while (pos != null && !Restoring.canPlace(level, pos, village.damageAt(pos).state())) {
            skipped.add(pos.asLong());
            pos = village.nextDamage(level, worker.blockPosition(), BuilderJob::isMine, skipped);
        }
        wall = pos == null;
        if (pos != null || !VillageConfig.WALLS.get() || village.wall().isResting(level.getGameTime())) {
            return pos;
        }
        piece = village.wall().next(level);
        return piece == null ? null : piece.pos();
    }

    @Nullable
    private BlockState wanted(BlockPos pos) {
        if (piece != null) {
            return piece.state();
        }
        Damage d = village.damageAt(pos);
        return d == null ? null : d.state();
    }

    @Override
    protected boolean isValid(BlockPos pos) {
        BlockState state = wanted(pos);
        if (state == null || !level.isLoaded(pos) || !Restoring.canPlace(level, pos, state)) {
            if (piece != null) {
                village.wall().skipColumn();
            } else {
                skipped.add(pos.asLong());
            }
            return false;
        }
        return true;
    }

    @Override
    protected ItemStack toolFor(BlockPos pos) {
        BlockState state = wanted(pos);
        ItemStack block = state == null ? ItemStack.EMPTY : new ItemStack(state.getBlock());
        return block.isEmpty() ? new ItemStack(Items.IRON_AXE) : block;
    }

    @Override
    protected void strike(BlockPos pos) {
        BlockState state = wanted(pos);
        if (state != null) {
            level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6F, 1.1F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5,
                    pos.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
        }
    }

    @Override
    protected void work(BlockPos pos) {
        BlockState state = wanted(pos);
        if (piece != null) {
            Restoring.place(level, pos, state);
            village.wall().built();
            village.supplies().useBlock();
            return;
        }
        if (Restoring.placeDamaged(level, village, pos, state)) {
            village.supplies().useBlock();
        }
        village.forgetDamage(pos);
    }

    @Override
    protected void unreachable(BlockPos pos) {
        if (piece != null) {
            village.wall().skipColumn();
        }
    }

    /** Roofs are high. Builders reach up with a pole instead of climbing. */
    @Override
    protected double reachUp() {
        return piece == null ? 8.0 : 5.0;
    }

    @Override
    protected int ticksPerBlock() {
        return 24;
    }

    @Override
    protected int maxBlocks() {
        return 32;
    }

    @Override
    protected boolean needsSpace() {
        return true;
    }
}
