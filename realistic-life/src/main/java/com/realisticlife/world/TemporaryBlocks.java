package com.realisticlife.world;

import com.realisticlife.config.CommonConfig;
import com.realisticlife.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Persistent list of the sources and puddles created by toilet interactions, with the game time at which each ends.
 * Only listed positions are ever restored; a source that a player placed with a bucket is not in the list and stays.
 */
public final class TemporaryBlocks extends SavedData {
    private static final String DATA_NAME = "realisticlife_temporary_blocks";
    private static final int RETRY_TICKS = 20;

    private final Map<BlockPos, Entry> entries = new HashMap<>();
    private long nextCheck = Long.MAX_VALUE;

    /** @param source true: normal water comes back, false: a puddle that dries up */
    public record Entry(boolean source, long expires) {
    }

    public static TemporaryBlocks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TemporaryBlocks::load, TemporaryBlocks::new, DATA_NAME);
    }

    public Map<BlockPos, Entry> entries() {
        return Map.copyOf(entries);
    }

    public void placeSource(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
            // Without neighbour updates, so that surrounding water does not start to drain.
            level.setBlock(pos, ModBlocks.URINE.get().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            add(level, pos, true);
        }
    }

    public void placePuddle(ServerLevel level, BlockPos pos) {
        if (level.isEmptyBlock(pos)) {
            level.setBlock(pos, ModBlocks.PUDDLE.get().defaultBlockState(), Block.UPDATE_ALL);
            add(level, pos, false);
        }
    }

    private void add(ServerLevel level, BlockPos pos, boolean source) {
        long expires = level.getGameTime() + CommonConfig.TEMPORARY_SECONDS.get() * 20L;
        entries.put(pos.immutable(), new Entry(source, expires));
        nextCheck = Math.min(nextCheck, expires);
        setDirty();
    }

    public void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (now < nextCheck) {
            return;
        }
        nextCheck = Long.MAX_VALUE;
        for (Iterator<Map.Entry<BlockPos, Entry>> iterator = entries.entrySet().iterator(); iterator.hasNext(); ) {
            Map.Entry<BlockPos, Entry> next = iterator.next();
            if (next.getValue().expires() > now) {
                nextCheck = Math.min(nextCheck, next.getValue().expires());
            } else if (level.isLoaded(next.getKey())) {
                iterator.remove();
                restore(level, next.getKey(), next.getValue());
                setDirty();
            } else {
                // Expired in an unloaded chunk: done as soon as somebody could see it.
                nextCheck = Math.min(nextCheck, now + RETRY_TICKS);
            }
        }
    }

    /** @return true if there was a temporary source here */
    public boolean restoreNow(ServerLevel level, BlockPos pos) {
        Entry entry = entries.get(pos);
        if (entry == null || !entry.source()) {
            return false;
        }
        entries.remove(pos);
        setDirty();
        return restore(level, pos, entry);
    }

    /** Leaves the place alone if a player has built something there in the meantime. */
    private static boolean restore(ServerLevel level, BlockPos pos, Entry entry) {
        BlockState state = level.getBlockState(pos);
        if (entry.source() && state.is(ModBlocks.URINE.get()) && state.getFluidState().isSource()) {
            return level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (!entry.source() && state.is(ModBlocks.PUDDLE.get())) {
            return level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        return false;
    }

    public static TemporaryBlocks load(CompoundTag tag) {
        TemporaryBlocks data = new TemporaryBlocks();
        for (Tag element : tag.getList("Blocks", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            data.entries.put(BlockPos.of(entry.getLong("Pos")),
                    new Entry(entry.getBoolean("Source"), entry.getLong("Expires")));
        }
        data.nextCheck = 0;
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        entries.forEach((pos, entry) -> {
            CompoundTag element = new CompoundTag();
            element.putLong("Pos", pos.asLong());
            element.putBoolean("Source", entry.source());
            element.putLong("Expires", entry.expires());
            list.add(element);
        });
        tag.put("Blocks", list);
        return tag;
    }
}
