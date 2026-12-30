package com.collidingplanets.server;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.network.SkyNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Runs the clock and tells the players. */
@Mod.EventBusSubscriber(modid = CollidingPlanets.ID)
public final class SkyDirector {
    private static final int SYNC_TICKS = 200;

    private SkyDirector() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        SkyData data = SkyData.get(server);
        boolean news = data.tick(server.overworld().getDayTime(), server.overworld().getRandom());
        if (news || server.getTickCount() % SYNC_TICKS == 0) {
            sendToAll(server);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SkyNetwork.sendTo(player, SkyData.get(player.server).state(clockRuns(player.server)));
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        SkyCommand.register(event.getDispatcher());
    }

    static void sendToAll(MinecraftServer server) {
        SkyNetwork.sendToAll(SkyData.get(server).state(clockRuns(server)));
    }

    private static boolean clockRuns(MinecraftServer server) {
        return server.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
    }
}
