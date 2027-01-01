package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import java.lang.reflect.Field;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/**
 * A player who steps over the edge of the finished land is one step further than the server has made the land. The server
 * made this chunk at once and stood still until it was ready, which takes seconds. Now the step is passed over, and a
 * later one counts. {@link EdgeOfLandClient} stops the player at the edge meanwhile.
 */
public final class EdgeOfLand {
    private static Field[] floating;

    private EdgeOfLand() {
    }

    public static boolean unfinished(ServerPlayer player, double x, double z) {
        if (!player.server.isSameThread() || player.isRemoved() || !Double.isFinite(x) || !Double.isFinite(z)) {
            return false;
        }
        int chunkX = Mth.floor(x) >> 4;
        int chunkZ = Mth.floor(z) >> 4;
        var chunks = player.serverLevel().getChunkSource();
        // A player sent far away by a command is the business of the game.
        return Math.abs(chunkX - player.chunkPosition().x) <= 4 && Math.abs(chunkZ - player.chunkPosition().z) <= 4
                && chunks.getChunkNow(chunkX, chunkZ) == null;
    }

    /** Waiting in the air is not flying, for which a server would throw the player out. */
    public static void waiting(ServerGamePacketListenerImpl connection) {
        try {
            if (floating == null) {
                floating = new Field[]{ObfuscationReflectionHelper.findField(ServerGamePacketListenerImpl.class, "f_9736_"),
                        ObfuscationReflectionHelper.findField(ServerGamePacketListenerImpl.class, "f_9738_")};
            }
            for (Field field : floating) {
                field.setBoolean(connection, false);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (floating == null) {
                floating = new Field[0];
                ModpackOptimizer.LOG.warn("Waiting for land: cannot tell the server that the player does not fly", e);
            }
        }
    }
}
