package com.enderguardian.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything the dragon remembers, saved with the world. */
public final class GuardianData extends SavedData {
    private static final String NAME = "enderguardian";

    private final Map<UUID, PlayerRecord> players = new HashMap<>();
    private WorldMode mode = WorldMode.UNDECIDED;
    private boolean wayOpened;
    private final Set<BlockPos> garden = new LinkedHashSet<>();

    public static GuardianData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GuardianData::load, GuardianData::new, NAME);
    }

    public static PlayerRecord of(ServerPlayer player) {
        return get(player.server).record(player.getUUID());
    }

    /** To be called after a change of a record. */
    public static void changed(ServerPlayer player) {
        get(player.server).setDirty();
    }

    public PlayerRecord record(UUID player) {
        return players.computeIfAbsent(player, id -> new PlayerRecord());
    }

    public Collection<PlayerRecord> records() {
        return Collections.unmodifiableCollection(players.values());
    }

    public WorldMode mode() {
        return mode;
    }

    public void setMode(WorldMode mode) {
        this.mode = mode;
        setDirty();
    }

    public boolean isWayOpened() {
        return wayOpened;
    }

    public void setWayOpened(boolean wayOpened) {
        this.wayOpened = wayOpened;
        setDirty();
    }

    /** Roots of the chorus plants she has planted. */
    public Set<BlockPos> garden() {
        return garden;
    }

    public static GuardianData load(CompoundTag tag) {
        GuardianData data = new GuardianData();
        try {
            data.mode = WorldMode.valueOf(tag.getString("Mode"));
        } catch (IllegalArgumentException unknown) {
            data.mode = WorldMode.UNDECIDED;
        }
        data.wayOpened = tag.getBoolean("WayOpened");
        for (long root : tag.getLongArray("Garden")) {
            data.garden.add(BlockPos.of(root));
        }
        CompoundTag list = tag.getCompound("Players");
        for (String key : list.getAllKeys()) {
            data.players.put(UUID.fromString(key), PlayerRecord.load(list.getCompound(key)));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putString("Mode", mode.name());
        tag.putBoolean("WayOpened", wayOpened);
        tag.putLongArray("Garden", garden.stream().mapToLong(BlockPos::asLong).toArray());
        CompoundTag list = new CompoundTag();
        players.forEach((id, record) -> list.put(id.toString(), record.save()));
        tag.put("Players", list);
        return tag;
    }
}
