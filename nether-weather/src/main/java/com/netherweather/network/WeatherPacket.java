package com.netherweather.network;

import com.netherweather.client.ClientWeather;
import com.netherweather.weather.WeatherStage;
import com.netherweather.weather.WeatherZone;
import com.netherweather.weather.ZoneWeather;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** The weather of all zones, about 80 bytes. Sent when a stage changes and to each player entering the Nether. */
public record WeatherPacket(long seed, ZoneWeather[] zones) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeLong(seed);
        for (ZoneWeather weather : zones) {
            buf.writeEnum(weather.stage());
            buf.writeVarLong(weather.start());
            buf.writeVarInt(weather.duration());
            buf.writeFloat(weather.from());
        }
    }

    public static WeatherPacket decode(FriendlyByteBuf buf) {
        long seed = buf.readLong();
        ZoneWeather[] zones = new ZoneWeather[WeatherZone.COUNT];
        for (int i = 0; i < zones.length; i++) {
            zones[i] = new ZoneWeather(buf.readEnum(WeatherStage.class), buf.readVarLong(),
                    Math.max(1, buf.readVarInt()), buf.readFloat());
        }
        return new WeatherPacket(seed, zones);
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientWeather.receive(this)));
        context.get().setPacketHandled(true);
    }
}
