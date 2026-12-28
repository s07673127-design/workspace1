package com.endcataclysm.network;

import com.endcataclysm.client.ClientPacketHandler;
import com.endcataclysm.event.ActiveEndEvent;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** Complete list of running events. Sent only when that list changes, and once to each player entering The End. */
public record SyncEventsPacket(List<ActiveEndEvent> events) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeCollection(events, (b, event) -> event.write(b));
    }

    public static SyncEventsPacket decode(FriendlyByteBuf buf) {
        return new SyncEventsPacket(buf.readList(ActiveEndEvent::read));
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.syncEvents(this)));
        context.get().setPacketHandled(true);
    }
}
