package com.realisticlife.network;

import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingMenu;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.toilet.ToiletInteraction;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.toilet.ToiletPose;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Clients only send wishes; the server checks them and sends the resulting state to everybody who can see it. */
public final class LifeNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            RealisticLife.id("main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private LifeNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, SyncLifePacket.class, SyncLifePacket::encode, SyncLifePacket::decode,
                SyncLifePacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, StartToilet.class, StartToilet::encode, StartToilet::decode, StartToilet::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2, CancelToilet.class, (packet, buf) -> { }, buf -> new CancelToilet(),
                CancelToilet::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, OpenClothing.class, (packet, buf) -> { }, buf -> new OpenClothing(),
                OpenClothing::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void sync(ServerPlayer player, PlayerLife life) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new SyncLifePacket(player.getId(), life.saveForClient()));
    }

    public static void syncTo(ServerPlayer viewer, ServerPlayer player, PlayerLife life) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer),
                new SyncLifePacket(player.getId(), life.saveForClient()));
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    private static void onServer(Supplier<NetworkEvent.Context> context, Consumer<ServerPlayer> task) {
        ServerPlayer player = context.get().getSender();
        if (player != null) {
            context.get().enqueueWork(() -> task.accept(player));
        }
        context.get().setPacketHandled(true);
    }

    public record StartToilet(ToiletNeed need, ToiletPose pose) {
        void encode(FriendlyByteBuf buf) {
            buf.writeEnum(need);
            buf.writeEnum(pose);
        }

        static StartToilet decode(FriendlyByteBuf buf) {
            return new StartToilet(buf.readEnum(ToiletNeed.class), buf.readEnum(ToiletPose.class));
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            onServer(context, player -> ToiletInteraction.start(player, need, pose));
        }
    }

    public record CancelToilet() {
        void handle(Supplier<NetworkEvent.Context> context) {
            onServer(context, ToiletInteraction::cancel);
        }
    }

    public record OpenClothing() {
        void handle(Supplier<NetworkEvent.Context> context) {
            onServer(context, player -> {
                PlayerLife life = PlayerLife.get(player);
                if (life != null && player.isAlive() && !player.isSpectator()) {
                    player.openMenu(new SimpleMenuProvider((id, inventory, owner) ->
                            new ClothingMenu(id, inventory, life.clothing()),
                            Component.translatable("container.realisticlife.clothing")));
                }
            });
        }
    }
}
