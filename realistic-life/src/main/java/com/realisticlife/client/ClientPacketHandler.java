package com.realisticlife.client;

import com.realisticlife.life.PlayerLife;
import com.realisticlife.network.SyncLifePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

public final class ClientPacketHandler {
    private ClientPacketHandler() {
    }

    public static void handle(SyncLifePacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getEntity(packet.entityId()) instanceof Player player) {
            PlayerLife life = PlayerLife.get(player);
            if (life != null) {
                life.loadOnClient(packet.data(), player.tickCount);
            }
        }
    }
}
