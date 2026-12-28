package com.endcataclysm.network;

import com.endcataclysm.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A purely visual bolt. No lightning entity exists, so nothing can burn, be damaged or be transformed. */
public record LightningPacket(double x, double y, double z, long seed) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeLong(seed);
    }

    public static LightningPacket decode(FriendlyByteBuf buf) {
        return new LightningPacket(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readLong());
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.lightning(this)));
        context.get().setPacketHandled(true);
    }
}
