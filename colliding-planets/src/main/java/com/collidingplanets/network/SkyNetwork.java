package com.collidingplanets.network;

import com.collidingplanets.CollidingPlanets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class SkyNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            CollidingPlanets.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private SkyNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, SkyState.class, SkyState::encode, SkyState::decode, SkyState::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendToAll(SkyState state) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), state);
    }

    public static void sendTo(ServerPlayer player, SkyState state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), state);
    }
}
