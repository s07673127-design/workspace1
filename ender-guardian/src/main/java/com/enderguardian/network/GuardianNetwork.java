package com.enderguardian.network;

import com.enderguardian.EnderGuardian;
import com.enderguardian.client.ClientPackets;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.dialogue.DialogueView;
import com.enderguardian.minigame.GameView;
import com.enderguardian.minigame.MiniGames;
import com.enderguardian.quest.QuestService;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Voice;
import com.enderguardian.voice.VoiceLines;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class GuardianNetwork {
    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(EnderGuardian.id("main"), () -> VERSION, VERSION::equals,
            VERSION::equals);

    /** @param close said to this player, so it is always well audible */
    public record VoicePacket(int entity, Component speaker, String line, int ticks, boolean close) {
        void write(FriendlyByteBuf buf) {
            buf.writeInt(entity);
            buf.writeComponent(speaker);
            buf.writeUtf(line);
            buf.writeVarInt(ticks);
            buf.writeBoolean(close);
        }

        static VoicePacket read(FriendlyByteBuf buf) {
            return new VoicePacket(buf.readInt(), buf.readComponent(), buf.readUtf(), buf.readVarInt(), buf.readBoolean());
        }
    }

    private record AnswerPacket(int answer) {
    }

    private record MovePacket(int move) {
    }

    private record TalkKeyPacket() {
    }

    private record JournalRequest() {
    }

    private GuardianNetwork() {
    }

    public static void register() {
        toClient(0, VoicePacket.class, VoicePacket::write, VoicePacket::read, () -> ClientPackets::voice);
        toClient(1, DialogueView.class, DialogueView::write, DialogueView::read, () -> ClientPackets::dialogue);
        toClient(2, Profile.class, Profile::write, Profile::read, () -> ClientPackets::profile);
        toServer(3, AnswerPacket.class, (packet, buf) -> buf.writeVarInt(packet.answer), buf -> new AnswerPacket(buf.readVarInt()),
                (packet, player) -> DialogueService.choose(player, packet.answer));
        toServer(4, TalkKeyPacket.class, (packet, buf) -> {
        }, buf -> new TalkKeyPacket(), (packet, player) -> DialogueService.onKey(player));
        toServer(5, JournalRequest.class, (packet, buf) -> {
        }, buf -> new JournalRequest(), (packet, player) -> syncProfile(player));
        toClient(6, GameView.class, GameView::write, GameView::read, () -> ClientPackets::game);
        toServer(7, MovePacket.class, (packet, buf) -> buf.writeInt(packet.move), buf -> new MovePacket(buf.readInt()),
                (packet, player) -> MiniGames.answer(player, packet.move));
    }

    /** The handler is only looked up while a packet is handled, so servers never load client classes. */
    private static <T> void toClient(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> writer, Function<FriendlyByteBuf, T> reader,
                                     Supplier<Consumer<T>> handler) {
        register(id, type, writer, reader, NetworkDirection.PLAY_TO_CLIENT, (packet, context) -> handler.get().accept(packet));
    }

    private static <T> void toServer(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> writer, Function<FriendlyByteBuf, T> reader,
                                     BiConsumer<T, ServerPlayer> handler) {
        register(id, type, writer, reader, NetworkDirection.PLAY_TO_SERVER, (packet, context) -> {
            if (context.getSender() != null) {
                handler.accept(packet, context.getSender());
            }
        });
    }

    private static <T> void register(int id, Class<T> type, BiConsumer<T, FriendlyByteBuf> writer, Function<FriendlyByteBuf, T> reader,
                                     NetworkDirection direction, BiConsumer<T, NetworkEvent.Context> handler) {
        CHANNEL.registerMessage(id, type, writer, reader, (packet, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> handler.accept(packet, context));
            context.setPacketHandled(true);
        }, Optional.of(direction));
    }

    private static void send(ServerPlayer player, Object packet) {
        if (!(player instanceof FakePlayer)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }
    }

    // ---- to clients ------------------------------------------------------------------------------------------------

    public static void sendVoice(ServerPlayer player, @Nullable Entity entity, Component speaker, VoiceLines.Line line, boolean close) {
        send(player, new VoicePacket(entity == null ? -1 : entity.getId(), speaker, line.id(), line.ticks(), close));
    }

    public static void sendDialogue(ServerPlayer player, DialogueView view) {
        send(player, view);
    }

    public static void sendGame(ServerPlayer player, GameView view) {
        send(player, view);
    }

    public static void sendLevelUp(ServerPlayer player, TrustLevel level) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
        // Not as a subtitle: that one is never wrapped, and long texts leave the screen.
        player.displayClientMessage(Component.translatable("level.enderguardian." + level.ordinal() + ".info").withStyle(ChatFormatting.LIGHT_PURPLE), false);
        player.connection.send(new ClientboundSetTitleTextPacket(level.title().copy().withStyle(ChatFormatting.LIGHT_PURPLE)));
        player.level().playSound(null, player, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6F, 1.0F);
    }

    public static void syncProfile(ServerPlayer player) {
        PlayerRecord record = GuardianData.of(player);
        send(player, new Profile(GuardianData.get(player.server).mode(), record.hasFlag(PlayerRecord.MET), Voice.speaker(record), record.trust(),
                record.memories(), record.completed().size(), QuestService.active(player).stream().map(quest -> new Profile.Entry(quest.title(),
                quest.goal(), QuestService.value(player, quest), quest.objective().count())).toList()));
    }

    // ---- to the server ---------------------------------------------------------------------------------------------

    /** @param answer number of the option, or -1 to leave */
    public static void answer(int answer) {
        CHANNEL.sendToServer(new AnswerPacket(answer));
    }

    /** @param move see {@link com.enderguardian.minigame.Board}, or one of the numbers in {@link MiniGames} */
    public static void move(int move) {
        CHANNEL.sendToServer(new MovePacket(move));
    }

    public static void talkKey() {
        CHANNEL.sendToServer(new TalkKeyPacket());
    }

    public static void requestProfile() {
        CHANNEL.sendToServer(new JournalRequest());
    }
}
