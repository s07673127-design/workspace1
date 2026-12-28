package com.enderguardian.world;

import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.trust.Trust;
import com.enderguardian.voice.Voice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Holds a memory of the dragon. Every player can wake every stone once. */
public final class MemoryStoneBlock extends Block {
    public static final int MEMORIES = 5;
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);

    public MemoryStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player user, InteractionHand hand, BlockHitResult hit) {
        if (user instanceof ServerPlayer player) {
            touch(player, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void touch(ServerPlayer player, BlockPos pos) {
        PlayerRecord record = GuardianData.of(player);
        if (GuardianData.get(player.server).mode() != WorldMode.PEACE || !record.hasFlag(PlayerRecord.MET)) {
            player.displayClientMessage(Component.translatable("message.enderguardian.stone_silent"), true);
            return;
        }
        if (!record.wake(pos)) {
            player.displayClientMessage(Component.translatable("message.enderguardian.stone_known"), true);
            return;
        }
        GuardianData.changed(player);
        player.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 90, 0.4, 0.8, 0.4, 0.08);
        player.level().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2.0F, 0.7F);
        Voice.say(player, record.memories() <= MEMORIES ? "memory_" + record.memories() : "found_shrine");
        Trust.change(player, 2);
        GuardianNetwork.syncProfile(player);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(ParticleTypes.PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 0.6 + random.nextDouble() * 0.6,
                pos.getZ() + random.nextDouble(), 0.0, 0.3, 0.0);
    }
}
