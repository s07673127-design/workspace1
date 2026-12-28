package com.endcataclysm.network;

import com.endcataclysm.EndCataclysm;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** Server to client only: clients never tell the server anything, so there is nothing to abuse. */
public final class ECNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            EndCataclysm.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ECNetwork() {
    }

    public static void register() {
        Optional<NetworkDirection> toClient = Optional.of(NetworkDirection.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(0, SyncEventsPacket.class, SyncEventsPacket::encode, SyncEventsPacket::decode,
                SyncEventsPacket::handle, toClient);
        CHANNEL.registerMessage(1, LightningPacket.class, LightningPacket::encode, LightningPacket::decode,
                LightningPacket::handle, toClient);
    }

    public static void sendToEnd(SyncEventsPacket packet) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(() -> Level.END), packet);
    }

    public static void sendTo(ServerPlayer player, SyncEventsPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendLightning(ServerLevel end, LightningPacket packet, double radius) {
        CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                packet.x(), packet.y(), packet.z(), radius, end.dimension())), packet);
    }
}
