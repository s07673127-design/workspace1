package com.netherweather.network;

import com.netherweather.NetherWeather;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class WeatherNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            NetherWeather.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private WeatherNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, WeatherPacket.class, WeatherPacket::encode, WeatherPacket::decode,
                WeatherPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendToNether(WeatherPacket packet) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(() -> Level.NETHER), packet);
    }

    public static void sendTo(ServerPlayer player, WeatherPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
