package com.livingvillages.network;

import com.livingvillages.LivingVillages;
import com.livingvillages.client.WorkPoses;
import com.livingvillages.work.Pose;
import java.util.Optional;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * One small packet, sent only when the pose of a working villager changes. Clients or servers without the mod can still
 * connect; they just miss the special arm poses.
 */
public final class VillageNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(LivingVillages.id("main"), () -> VERSION,
            NetworkRegistry.acceptMissingOr(VERSION), NetworkRegistry.acceptMissingOr(VERSION));

    public record PosePacket(int entity, Pose pose, Optional<BlockPos> target) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(entity);
            buf.writeEnum(pose);
            buf.writeOptional(target, FriendlyByteBuf::writeBlockPos);
        }

        static PosePacket read(FriendlyByteBuf buf) {
            return new PosePacket(buf.readVarInt(), buf.readEnum(Pose.class), buf.readOptional(FriendlyByteBuf::readBlockPos));
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WorkPoses.set(entity, pose, target.orElse(null))));
            context.get().setPacketHandled(true);
        }
    }

    private VillageNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, PosePacket.class, PosePacket::write, PosePacket::read, PosePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendPose(Villager villager, Pose pose, @Nullable BlockPos target) {
        if (villager.level() instanceof ServerLevel level) {
            for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(villager.chunkPosition(), false)) {
                sendPose(player, villager, pose, target);
            }
        }
    }

    public static void sendPose(ServerPlayer player, Villager villager, Pose pose, @Nullable BlockPos target) {
        if (player.connection != null && CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.sendTo(new PosePacket(villager.getId(), pose, Optional.ofNullable(target)), player.connection.connection,
                    NetworkDirection.PLAY_TO_CLIENT);
        }
    }
}
