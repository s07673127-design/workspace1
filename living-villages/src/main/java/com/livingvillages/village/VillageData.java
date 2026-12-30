package com.livingvillages.village;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/** Everything the mod remembers about one dimension. */
public final class VillageData extends SavedData {
    private static final String NAME = "livingvillages";

    private final List<Village> villages = new ArrayList<>();
    /** Blocks placed by players near villages, by chunk. Workers never touch these. */
    private final Long2ObjectMap<LongOpenHashSet> playerBlocks = new Long2ObjectOpenHashMap<>();
    private int nextId = 1;

    public static VillageData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(tag -> load(level, tag), VillageData::new, NAME);
    }

    public List<Village> villages() {
        return villages;
    }

    public Village create(BlockPos center) {
        Village village = new Village(this, nextId++, center);
        villages.add(village);
        setDirty();
        return village;
    }

    public void remove(Village village) {
        villages.remove(village);
        setDirty();
    }

    /** The village whose area, widened by the margin, holds this position. */
    @Nullable
    public Village at(BlockPos pos, int margin) {
        Village best = null;
        double distance = Double.MAX_VALUE;
        for (Village v : villages) {
            if (v.contains(pos, margin)) {
                double d = v.center().distSqr(pos);
                if (d < distance) {
                    distance = d;
                    best = v;
                }
            }
        }
        return best;
    }

    public void markPlayerBlock(BlockPos pos) {
        if (playerBlocks.computeIfAbsent(ChunkPos.asLong(pos), k -> new LongOpenHashSet()).add(pos.asLong())) {
            setDirty();
        }
    }

    public void unmarkPlayerBlock(BlockPos pos) {
        LongOpenHashSet set = playerBlocks.get(ChunkPos.asLong(pos));
        if (set != null && set.remove(pos.asLong())) {
            if (set.isEmpty()) {
                playerBlocks.remove(ChunkPos.asLong(pos));
            }
            setDirty();
        }
    }

    public boolean isPlayerBlock(BlockPos pos) {
        LongOpenHashSet set = playerBlocks.get(ChunkPos.asLong(pos));
        return set != null && set.contains(pos.asLong());
    }

    /** True when a player built at or directly around this position. */
    public boolean isPlayerArea(BlockPos pos, int distance) {
        if (playerBlocks.isEmpty()) {
            return false;
        }
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-distance, -distance, -distance), pos.offset(distance, distance, distance))) {
            if (isPlayerBlock(p)) {
                return true;
            }
        }
        return false;
    }

    private static VillageData load(ServerLevel level, CompoundTag tag) {
        VillageData data = new VillageData();
        data.nextId = Math.max(1, tag.getInt("NextId"));
        for (Tag t : tag.getList("Villages", Tag.TAG_COMPOUND)) {
            data.villages.add(Village.load(data, level, (CompoundTag) t));
        }
        for (Tag t : tag.getList("PlayerBlocks", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            data.playerBlocks.put(c.getLong("Chunk"), new LongOpenHashSet(c.getLongArray("Blocks")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("NextId", nextId);
        ListTag list = new ListTag();
        villages.forEach(v -> list.add(v.save()));
        tag.put("Villages", list);
        ListTag blocks = new ListTag();
        playerBlocks.forEach((chunk, set) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Chunk", chunk);
            c.putLongArray("Blocks", set.toLongArray());
            blocks.add(c);
        });
        tag.put("PlayerBlocks", blocks);
        return tag;
    }
}
