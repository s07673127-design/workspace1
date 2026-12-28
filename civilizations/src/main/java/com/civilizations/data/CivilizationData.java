package com.civilizations.data;

import com.civilizations.api.Civilization;
import com.civilizations.citizen.Memory;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Reputation, memories and quests of all players, saved with the world. */
public final class CivilizationData extends SavedData {
    private static final String NAME = "civilizations";

    private final Map<UUID, PlayerRecord> players = new HashMap<>();

    public static CivilizationData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(CivilizationData::load, CivilizationData::new, NAME);
    }

    public static PlayerRecord of(ServerPlayer player) {
        return get(player.server).record(player.getUUID());
    }

    public PlayerRecord record(UUID player) {
        return players.computeIfAbsent(player, id -> new PlayerRecord());
    }

    public void setReputation(UUID player, Civilization civilization, double value) {
        record(player).setReputation(civilization, value);
        setDirty();
    }

    public void remember(UUID player, Civilization civilization, Memory memory) {
        record(player).remember(civilization, memory);
        setDirty();
    }

    /** To be called after a change of quest progress. */
    public static void changed(ServerPlayer player) {
        CivilizationData data = get(player.server);
        data.record(player.getUUID()).markUnsent();
        data.setDirty();
    }

    public static CivilizationData load(CompoundTag tag) {
        CivilizationData data = new CivilizationData();
        CompoundTag list = tag.getCompound("Players");
        for (String key : list.getAllKeys()) {
            data.players.put(UUID.fromString(key), PlayerRecord.load(list.getCompound(key)));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag list = new CompoundTag();
        players.forEach((id, record) -> list.put(id.toString(), record.save()));
        tag.put("Players", list);
        return tag;
    }
}
