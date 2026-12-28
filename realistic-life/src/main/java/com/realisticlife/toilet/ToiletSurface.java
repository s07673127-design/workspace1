package com.realisticlife.toilet;

import com.realisticlife.config.CommonConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.registry.ModBlocks;
import com.realisticlife.world.WasteBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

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

    /** Urination hits what the stream hits, everything else happens right below the player. */
    public static ToiletSurface find(ServerPlayer player, ToiletNeed need, boolean female) {
        if (need == ToiletNeed.URINATION) {
            PlayerLife life = PlayerLife.get(player);
            Stream stream = Stream.trace(player, player.position(), player.getYRot(), player.getXRot(),
                    life == null ? ToiletPose.STANDING : life.pose(), !female, CommonConfig.STREAM_RANGE.get(), 1.0F);
            return find(player.level(), BlockPos.containing(stream.end()));
        }
        return find(player.level(), BlockPos.containing(player.position().add(0.0, 0.05, 0.0)));
    }

    public static ToiletSurface find(Level level, BlockPos start) {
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
