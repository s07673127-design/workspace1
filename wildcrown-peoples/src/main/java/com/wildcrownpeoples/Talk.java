package com.wildcrownpeoples;

import com.wildcrownpeoples.client.TalkScreen;
import com.wildcrownpeoples.entity.Member;
import com.wildcrownpeoples.quest.Quests;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.function.Supplier;

/** What the peoples say, and the window in which a player answers. */
public final class Talk {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(WildcrownPeoples.id("talk"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Talk() {
    }

    /** Server to player: open the window. Each answer is a text; its number goes back. */
    public record Open(int entity, Component text, List<Component> answers) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entity);
            buffer.writeComponent(text);
            buffer.writeCollection(answers, FriendlyByteBuf::writeComponent);
        }

        static Open read(FriendlyByteBuf buffer) {
            return new Open(buffer.readVarInt(), buffer.readComponent(), buffer.readList(FriendlyByteBuf::readComponent));
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TalkScreen.open(this)));
            context.get().setPacketHandled(true);
        }
    }

    public record Answer(int entity, int number) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entity);
            buffer.writeVarInt(number);
        }

        static Answer read(FriendlyByteBuf buffer) {
            return new Answer(buffer.readVarInt(), buffer.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            ServerPlayer player = context.get().getSender();
            context.get().enqueueWork(() -> answer(player, this));
            context.get().setPacketHandled(true);
        }
    }

    static void register() {
        CHANNEL.registerMessage(0, Open.class, Open::write, Open::read, Open::handle);
        CHANNEL.registerMessage(1, Answer.class, Answer::write, Answer::read, Answer::handle);
    }

    public static void answer(ServerPlayer player, Answer answer) {
        if (player == null || !(player.level().getEntity(answer.entity) instanceof Member member) || !member.isAlive()
                || member.distanceToSqr(player) > 32 * 32) {
            return;
        }
        if (member.people().takesToll()) {
            member.toll().answer(player, answer.number == 0);
        } else {
            Quests.answer(player, member, answer.number);
        }
    }

    public static void send(Answer answer) {
        CHANNEL.sendToServer(answer);
    }

    public static void open(ServerPlayer player, Member member, Component text, Component... answers) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Open(member.getId(), text, List.of(answers)));
    }

    public static void toll(ServerPlayer player, Member leader, int price) {
        String key = "talk.wildcrownpeoples." + leader.people() + ".toll";
        open(player, leader, Component.translatable(key, price), Component.translatable("talk.wildcrownpeoples.pay", price),
                Component.translatable("talk.wildcrownpeoples.refuse"));
    }

    /** One sentence in the chat of this player. */
    public static void say(ServerPlayer player, Member member, String what) {
        player.sendSystemMessage(Component.translatable("talk.wildcrownpeoples.says", member.getDisplayName().copy().withStyle(ChatFormatting.GOLD),
                Component.translatable("talk.wildcrownpeoples." + member.people() + "." + what)));
    }
}
