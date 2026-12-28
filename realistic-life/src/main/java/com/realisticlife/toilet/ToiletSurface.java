package com.realisticlife.toilet;

import com.realisticlife.registry.ModBlocks;
import com.realisticlife.world.WasteBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What lies below the player during an interaction.
 *
 * @param pos the fluid or toilet block itself, for ground the free block on top of it
 */
public record ToiletSurface(Kind kind, BlockPos pos) {
    private static final int REACH = 8;

    public enum Kind {
        /** Normal water source, which can turn into a temporary source. */
        WATER,
        /** Lava, flowing water and fluids of other mods: never changed. */
        OTHER_FLUID,
        /** A sturdy surface with a free block or existing waste on top. */
        GROUND,
        TOILET,
        /** Everything else. */
        UNSUITABLE
    }

    /** Male characters can aim with their view while urinating; everything else happens right below the player. */
    public static ToiletSurface find(ServerPlayer player, ToiletNeed need, boolean female) {
        Vec3 origin = player.position().add(0.0, 0.05, 0.0);
        if (need == ToiletNeed.URINATION && !female) {
            Vec3 waist = player.position().add(0.0, 0.8, 0.0);
            Vec3 ahead = waist.add(Vec3.directionFromRotation(0.0F, player.getYRot()));
            boolean free = player.level().clip(new ClipContext(waist, ahead, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
            if (free) {
                origin = ahead.add(0.0, -0.75, 0.0);
            }
        }
        return find(player.serverLevel(), BlockPos.containing(origin));
    }

    static ToiletSurface find(ServerLevel level, BlockPos start) {
        BlockPos.MutableBlockPos pos = start.mutable();
        for (int i = 0; i <= REACH; i++, pos.move(Direction.DOWN)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.TOILETS)) {
                return new ToiletSurface(Kind.TOILET, pos.immutable());
            }
            if (state.getBlock() instanceof WasteBlock) {
                return new ToiletSurface(Kind.GROUND, pos.immutable());
            }
            if (!state.getFluidState().isEmpty()) {
                // Only plain water blocks: a waterlogged fence or kelp must not be replaced.
                boolean source = state.is(Blocks.WATER) && state.getFluidState().isSource();
                return new ToiletSurface(source ? Kind.WATER : Kind.OTHER_FLUID, pos.immutable());
            }
            if (!state.getCollisionShape(level, pos).isEmpty()) {
                BlockPos above = pos.above();
                BlockState cover = level.getBlockState(above);
                boolean free = cover.isAir() || cover.getBlock() instanceof WasteBlock || cover.is(ModBlocks.PUDDLE.get());
                return new ToiletSurface(free && state.isFaceSturdy(level, pos, Direction.UP)
                        ? Kind.GROUND : Kind.UNSUITABLE, above);
            }
        }
        return new ToiletSurface(Kind.UNSUITABLE, start);
    }
}
