package com.endcataclysm.client;

import com.endcataclysm.client.render.LightningRenderer;
import com.endcataclysm.event.EndEventManager;
import com.endcataclysm.network.LightningPacket;
import com.endcataclysm.network.SyncEventsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/** Client side of the packets. Kept apart so a dedicated server never loads client classes. */
public final class ClientPacketHandler {
    private ClientPacketHandler() {
    }

    public static void syncEvents(SyncEventsPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && EndEventManager.isEnd(level)) {
            ClientEventState.sync(level, packet.events());
        }
    }

    public static void lightning(LightningPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && EndEventManager.isEnd(level)) {
            LightningRenderer.strike(level, packet.x(), packet.y(), packet.z(), packet.seed());
        }
    }
}
