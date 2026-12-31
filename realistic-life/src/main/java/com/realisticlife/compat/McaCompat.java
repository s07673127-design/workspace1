package com.realisticlife.compat;

import forge.net.conczin.mca.entity.ai.relationship.AgeState;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import forge.net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** Reads the character that the player created in Minecraft Comes Alive. Nothing is ever written to it. */
public final class McaCompat {
    private McaCompat() {
    }

    /**
     * MCA also lets players create children. They get no toilet poses, no toilet camera and no bra slot. A player without
     * an MCA character has the normal Minecraft body.
     */
    public static boolean isAdult(ServerPlayer player) {
        return character(player)
                .map(data -> !data.isEntityDataSet()
                        || data.getEntityData().getInt("AgeState") == AgeState.ADULT.ordinal()).orElse(true);
    }

    public static boolean isFemale(ServerPlayer player) {
        return character(player)
                .map(data -> data.getGender() == Gender.FEMALE).orElse(false);
    }

    /** MCA keeps all characters in the Overworld. Asked for another dimension it finds nobody. */
    private static Optional<PlayerSaveData> character(ServerPlayer player) {
        return PlayerSaveData.getIfPresent(player.server.overworld(), player.getUUID());
    }
}
