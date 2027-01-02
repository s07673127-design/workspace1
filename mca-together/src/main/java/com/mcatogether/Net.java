package com.mcatogether;

import com.mcatogether.client.Stage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class Net {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(McaTogether.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Net() {
    }

    /** From the player: do this with that villager. */
    public record Ask(int npc, Act act, int choice) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(npc).writeEnum(act).writeVarInt(choice);
        }

        static Ask read(FriendlyByteBuf buffer) {
            return new Ask(buffer.readVarInt(), buffer.readEnum(Act.class), buffer.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            ServerPlayer player = context.get().getSender();
            context.get().enqueueWork(() -> Scenes.ask(player, npc, act, choice));
            context.get().setPacketHandled(true);
        }
    }

    /** From the player: enough of it. */
    public record Enough() {
        void handle(Supplier<NetworkEvent.Context> context) {
            ServerPlayer player = context.get().getSender();
            context.get().enqueueWork(() -> Scenes.stop(player));
            context.get().setPacketHandled(true);
        }
    }

    /** To everybody near: these two do this, standing at these places. {@code player} is -1 when the NPC is alone. */
    public record Show(Act act, int player, int npc, int age, int ticks, Vec3 playerAt, Vec3 npcAt, float playerYaw, float npcYaw, int detail) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeEnum(act).writeVarInt(player).writeVarInt(npc).writeVarInt(age).writeVarInt(ticks);
            for (Vec3 at : new Vec3[]{playerAt, npcAt}) {
                buffer.writeDouble(at.x).writeDouble(at.y).writeDouble(at.z);
            }
            buffer.writeFloat(playerYaw).writeFloat(npcYaw);
            buffer.writeVarInt(detail);
        }

        static Show read(FriendlyByteBuf buffer) {
            return new Show(buffer.readEnum(Act.class), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                    new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
                    buffer.readFloat(), buffer.readFloat(), buffer.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Stage.begin(this)));
            context.get().setPacketHandled(true);
        }
    }

    public record Over(int player, int npc) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(player).writeVarInt(npc);
        }

        static Over read(FriendlyByteBuf buffer) {
            return new Over(buffer.readVarInt(), buffer.readVarInt());
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Stage.end(this)));
            context.get().setPacketHandled(true);
        }
    }

    /** To everybody near: how urgent it is for this villager, in percent, and whether they are on their way. */
    public record Needs(int npc, int pee, int poop, boolean walks) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(npc).writeByte(pee).writeByte(poop).writeBoolean(walks);
        }

        static Needs read(FriendlyByteBuf buffer) {
            return new Needs(buffer.readVarInt(), buffer.readByte(), buffer.readByte(), buffer.readBoolean());
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mcatogether.client.NeedSigns.put(this)));
            context.get().setPacketHandled(true);
        }
    }

    /** To everybody near: 0 to 100 from the first day to the birth, -1 for nobody in there. */
    public record Belly(int who, int progress) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(who).writeByte(progress);
        }

        static Belly read(FriendlyByteBuf buffer) {
            return new Belly(buffer.readVarInt(), buffer.readByte());
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mcatogether.client.Belly.put(this)));
            context.get().setPacketHandled(true);
        }
    }

    /** To everybody near: this is what they try on. */
    public record Dress(int npc, String clothes) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(npc).writeUtf(clothes);
        }

        static Dress read(FriendlyByteBuf buffer) {
            return new Dress(buffer.readVarInt(), buffer.readUtf());
        }

        void handle(Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mcatogether.client.Worn.put(this)));
            context.get().setPacketHandled(true);
        }
    }

    static void register() {
        CHANNEL.registerMessage(0, Ask.class, Ask::write, Ask::read, Ask::handle);
        CHANNEL.registerMessage(1, Enough.class, (message, buffer) -> { }, buffer -> new Enough(), Enough::handle);
        CHANNEL.registerMessage(2, Show.class, Show::write, Show::read, Show::handle);
        CHANNEL.registerMessage(3, Over.class, Over::write, Over::read, Over::handle);
        CHANNEL.registerMessage(6, Dress.class, Dress::write, Dress::read, Dress::handle);
        CHANNEL.registerMessage(5, Belly.class, Belly::write, Belly::read, Belly::handle);
        CHANNEL.registerMessage(4, Needs.class, Needs::write, Needs::read, Needs::handle);
    }

    public static void toServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    static void around(Entity entity, Object message) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }

    static void to(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
