package com.collidingplanets.network;

import com.collidingplanets.client.ClientSky;
import com.collidingplanets.event.ActiveEvent;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * Everything a client needs to draw the sky.
 *
 * @param clockRuns whether the countdown moves on by itself
 * @param finaleAge ticks since the collision began, -1 before it
 */
public record SkyState(long elapsed, boolean clockRuns, int finaleAge, int finaleLength, List<ActiveEvent> events) {
    void encode(FriendlyByteBuf buf) {
        buf.writeVarLong(elapsed).writeBoolean(clockRuns);
        buf.writeInt(finaleAge);
        buf.writeVarInt(finaleLength);
        buf.writeCollection(events, (b, e) -> e.write(b));
    }

    static SkyState decode(FriendlyByteBuf buf) {
        return new SkyState(buf.readVarLong(), buf.readBoolean(), buf.readInt(), buf.readVarInt(),
                buf.readList(ActiveEvent::read));
    }

    void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSky.receive(this)));
        context.get().setPacketHandled(true);
    }
}
