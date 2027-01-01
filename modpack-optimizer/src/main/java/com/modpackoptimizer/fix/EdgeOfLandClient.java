package com.modpackoptimizer.fix;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * The other half of {@link EdgeOfLand}: the player stops at the edge of the land there is, for the moment until the next
 * piece arrives. The game lets them walk on into the emptiness, where they fall.
 */
public final class EdgeOfLandClient {
    /** Steps, so about a minute; afterwards something else is wrong and the game goes on as ever. */
    private static final int LONGEST_WAIT = 1200;
    private static int waited;

    private EdgeOfLandClient() {
    }

    public static Vec3 step(Entity entity, Vec3 step) {
        var player = Minecraft.getInstance().player;
        if (player == null || entity != player && entity != player.getControlledVehicle()) {
            return step;
        }
        int chunkX = Mth.floor(entity.getX()) >> 4;
        int chunkZ = Mth.floor(entity.getZ()) >> 4;
        Level level = entity.level();
        if (!there(level, chunkX, chunkZ)) {
            // Just arrived in another place or world: wait here instead of falling through land that is still to come.
            return ++waited <= LONGEST_WAIT ? Vec3.ZERO : step;
        }
        waited = 0;
        int nextX = Mth.floor(entity.getX() + step.x) >> 4;
        int nextZ = Mth.floor(entity.getZ() + step.z) >> 4;
        if (chunkX == nextX && chunkZ == nextZ) {
            return step;
        }
        if (there(level, nextX, nextZ)) {
            return step;
        }
        // Along the edge there is still a way.
        if (nextX != chunkX && there(level, chunkX, nextZ)) {
            return new Vec3(0.0, step.y, step.z);
        }
        if (nextZ != chunkZ && there(level, nextX, chunkZ)) {
            return new Vec3(step.x, step.y, 0.0);
        }
        return new Vec3(0.0, step.y, 0.0);
    }

    private static boolean there(Level level, int x, int z) {
        return level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) != null;
    }
}
