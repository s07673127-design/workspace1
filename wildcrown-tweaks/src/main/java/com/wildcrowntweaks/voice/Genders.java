package com.wildcrowntweaks.voice;

import com.wildcrowntweaks.WildcrownTweaks;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import forge.net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tells every client who is a woman. Minecraft Comes Alive answers that question on the client late, and not at all while its
 * player model is switched off, so the server reads it from the saved character.
 */
public final class Genders {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(WildcrownTweaks.MOD_ID, "genders"),
            () -> VERSION, NetworkRegistry.acceptMissingOr(VERSION), NetworkRegistry.acceptMissingOr(VERSION));

    /** On the server: what the clients were told. */
    private static final Map<UUID, Boolean> TOLD = new HashMap<>();
    /** On the client. */
    private static final Set<UUID> WOMEN = ConcurrentHashMap.newKeySet();

    public record Message(UUID player, boolean female) {
        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(player).writeBoolean(female);
        }

        private static Message read(FriendlyByteBuf buffer) {
            return new Message(buffer.readUUID(), buffer.readBoolean());
        }
    }

    private Genders() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, Message.class, Message::write, Message::read, (message, context) -> {
            context.get().enqueueWork(() -> receive(message));
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        if (ModList.get().isLoaded("mca")) {
            MinecraftForge.EVENT_BUS.register(Genders.class);
        }
    }

    private static void receive(Message message) {
        if (message.female) {
            WOMEN.add(message.player);
        } else {
            WOMEN.remove(message.player);
        }
    }

    public static boolean isWoman(UUID player) {
        return WOMEN.contains(player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TOLD.forEach((id, female) -> CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Message(id, female)));
            TOLD.remove(player.getUUID());
            update(player);
        }
    }

    /** The character can be changed at any time, so it is looked up again every second. */
    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            update(player);
        }
    }

    private static void update(ServerPlayer player) {
        boolean female = Mca.isFemale(player);
        Boolean before = TOLD.put(player.getUUID(), female);
        if (before == null || before != female) {
            CHANNEL.send(PacketDistributor.ALL.noArg(), new Message(player.getUUID(), female));
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        TOLD.clear();
    }

    /** Apart, because MCA may be missing. */
    private static final class Mca {
        private static boolean isFemale(ServerPlayer player) {
            return PlayerSaveData.getIfPresent(player.server.overworld(), player.getUUID()).map(data -> data.getGender() == Gender.FEMALE).orElse(false);
        }
    }
}
