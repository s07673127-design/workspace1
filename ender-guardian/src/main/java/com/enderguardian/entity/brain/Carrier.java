package com.enderguardian.entity.brain;

import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.world.SafeSpots;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Something she does together with one player whom she holds or who sits on her. Sneaking always ends it. */
abstract class Carrier implements Behaviour {
    final GuardianDragon dragon;
    @Nullable
    ServerPlayer player;
    int time;

    Carrier(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    /** The player wants to get off. */
    abstract void onSneak();

    final boolean holds(ServerPlayer other) {
        return player == other && other.getVehicle() == dragon;
    }

    /** The player died, left, or is somewhere else. */
    final boolean isLost(ServerPlayer friend) {
        return friend.isRemoved() || !friend.isAlive() || friend.isSpectator() || friend.level() != dragon.level() || friend.distanceTo(dragon) > 90.0F;
    }

    final boolean lift(ServerPlayer friend) {
        friend.stopFallFlying();
        friend.stopUsingItem();
        return friend.getVehicle() == dragon || friend.startRiding(dragon, true);
    }

    /** Puts the player on solid ground, as close to the given place as possible. */
    final void release(ServerPlayer friend, Vec3 place) {
        if (friend.getVehicle() != dragon) {
            return;
        }
        player = null;
        Vec3 safe = SafeSpots.confirm(friend, SafeSpots.ground(friend.serverLevel(), place));
        dragon.setDismountAt(safe);
        friend.stopRiding();
        friend.teleportTo(safe.x, safe.y, safe.z);
        friend.fallDistance = 0.0F;
        dragon.setDismountAt(null);
        SafeSpots.protect(friend, 40);
    }

    /** Ends in every state without leaving the player in the air. */
    void finish() {
        ServerPlayer friend = player;
        if (friend != null) {
            release(friend, friend.position());
        }
        player = null;
    }

    @Override
    public void stop() {
        finish();
    }
}
