package com.civilizations.network;

import com.civilizations.Civilizations;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.api.Profession;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Gender;
import com.civilizations.client.ClientPackets;
import com.civilizations.data.CivilizationData;
import com.civilizations.data.PlayerRecord;
import com.civilizations.dialogue.DialogueService;
import com.civilizations.dialogue.DialogueView;
import com.civilizations.quest.QuestService;
import com.civilizations.quest.QuestView;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Small packets, sent only when something changes or a screen is opened. */
public final class CivNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(Civilizations.id("main"), () -> VERSION,
            VERSION::equals, VERSION::equals);

    public record CitizenPacket(int entity, ResourceLocation profession, Gender gender, String name, boolean captive) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(entity);
            buf.writeResourceLocation(profession);
            buf.writeEnum(gender);
            buf.writeUtf(name);
            buf.writeBoolean(captive);
        }

        static CitizenPacket read(FriendlyByteBuf buf) {
            return new CitizenPacket(buf.readVarInt(), buf.readResourceLocation(), buf.readEnum(Gender.class), buf.readUtf(),
                    buf.readBoolean());
        }

        public void apply(Entity target) {
            Citizen citizen = Citizen.get(target);
            Profession job = CivilizationsApi.profession(profession);
            if (citizen != null && job != null) {
                citizen.identify(job, gender, name, 0L, captive);
            }
        }
    }

    public record QuestBoardPacket(int entity, ResourceLocation civilization, String name, List<QuestView> quests) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(entity);
            buf.writeResourceLocation(civilization);
            buf.writeUtf(name);
            buf.writeCollection(quests, (out, quest) -> quest.write(out));
        }

        static QuestBoardPacket read(FriendlyByteBuf buf) {
            return new QuestBoardPacket(buf.readVarInt(), buf.readResourceLocation(), buf.readUtf(), buf.readList(QuestView::read));
        }
    }

    private record ChoicePacket(int entity, String action) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(entity);
            buf.writeUtf(action, 32);
        }

        static ChoicePacket read(FriendlyByteBuf buf) {
            return new ChoicePacket(buf.readVarInt(), buf.readUtf(32));
        }
    }

    private record QuestChoicePacket(int entity, ResourceLocation quest, String action) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(entity);
            buf.writeResourceLocation(quest);
            buf.writeUtf(action, 32);
        }

        static QuestChoicePacket read(FriendlyByteBuf buf) {
            return new QuestChoicePacket(buf.readVarInt(), buf.readResourceLocation(), buf.readUtf(32));
        }
    }

    private record ProfileRequest() {
    }

    private CivNetwork() {
    }

    public static void register() {
        toClient(0, CitizenPacket.class, CitizenPacket::write, CitizenPacket::read, () -> ClientPackets::citizen);
        toClient(1, Profile.class, Profile::write, Profile::read, () -> ClientPackets::profile);
        toClient(2, DialogueView.class, DialogueView::write, DialogueView::read, () -> ClientPackets::dialogue);
        toClient(3, QuestBoardPacket.class, QuestBoardPacket::write, QuestBoardPacket::read, () -> ClientPackets::questBoard);
        toServer(4, ChoicePacket.class, ChoicePacket::write, ChoicePacket::read,
                (packet, player) -> DialogueService.choose(player, packet.entity, packet.action));
        toServer(5, QuestChoicePacket.class, QuestChoicePacket::write, QuestChoicePacket::read,
                (packet, player) -> DialogueService.chooseQuest(player, packet.entity, packet.quest, packet.action));
        toServer(6, ProfileRequest.class, (packet, buf) -> {
        }, buf -> new ProfileRequest(), (packet, player) -> syncProfile(player));
    }

    /** The handler is only looked up while a packet is handled, so servers never load client classes. */
    private static <T> void toClient(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> writer,
                                     Function<FriendlyByteBuf, T> reader, Supplier<Consumer<T>> handler) {
        register(id, type, writer, reader, NetworkDirection.PLAY_TO_CLIENT, (packet, context) -> handler.get().accept(packet));
    }

    private static <T> void toServer(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> writer,
                                     Function<FriendlyByteBuf, T> reader, BiConsumer<T, ServerPlayer> handler) {
        register(id, type, writer, reader, NetworkDirection.PLAY_TO_SERVER, (packet, context) -> {
            if (context.getSender() != null) {
                handler.accept(packet, context.getSender());
            }
        });
    }

    private static <T> void register(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> writer,
                                     Function<FriendlyByteBuf, T> reader, NetworkDirection direction,
                                     BiConsumer<T, NetworkEvent.Context> handler) {
        CHANNEL.registerMessage(id, type, writer, reader, (packet, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> handler.accept(packet, context));
            context.setPacketHandled(true);
        }, Optional.of(direction));
    }

    // ---- to clients ------------------------------------------------------------------------------------------------

    private static CitizenPacket packet(Entity entity, Citizen citizen) {
        return new CitizenPacket(entity.getId(), citizen.profession().id(), citizen.gender(), citizen.name(), citizen.isCaptive());
    }

    public static void syncCitizen(Entity entity, Citizen citizen) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), packet(entity, citizen));
    }

    public static void syncCitizenTo(ServerPlayer player, Entity entity, Citizen citizen) {
        send(player, packet(entity, citizen));
    }

    public static void syncProfile(ServerPlayer player) {
        PlayerRecord record = CivilizationData.of(player);
        send(player, new Profile(CivilizationsApi.civilizations().stream().filter(civilization -> civilization.enabled().getAsBoolean())
                .map(civilization -> new Profile.Standing(civilization.id(), (float) record.reputation(civilization),
                        record.memories(civilization))).toList(), QuestService.active(player)));
    }

    public static void sendDialogue(ServerPlayer player, DialogueView view) {
        send(player, view);
    }

    public static void sendQuestBoard(ServerPlayer player, Mob giver, Citizen citizen) {
        send(player, new QuestBoardPacket(giver.getId(), citizen.civilization().id(), citizen.name(),
                QuestService.board(player, citizen)));
    }

    private static void send(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    // ---- to the server ---------------------------------------------------------------------------------------------

    public static void choose(int entity, String action) {
        CHANNEL.sendToServer(new ChoicePacket(entity, action));
    }

    public static void chooseQuest(int entity, ResourceLocation quest, String action) {
        CHANNEL.sendToServer(new QuestChoicePacket(entity, quest, action));
    }

    public static void requestProfile() {
        CHANNEL.sendToServer(new ProfileRequest());
    }
}
