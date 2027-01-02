package com.mcatogether;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** What villagers have left behind, and when it is gone. Kept in the save, so that nothing stays for ever. */
public final class Litter extends SavedData {
    private record Entry(Block block, long until) {
    }

    private final Map<BlockPos, Entry> entries = new HashMap<>();

    public static Litter of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(tag -> load(level, tag), Litter::new, "mcatogether_litter");
    }

    /** Only into air above firm ground; never replaces anything. */
    public boolean put(ServerLevel level, BlockPos pos, BlockState state, long ticks) {
        if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) {
            return false;
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        entries.put(pos.immutable(), new Entry(state.getBlock(), level.getGameTime() + ticks));
        setDirty();
        return true;
    }

    /** It is used again: stays that long from now on. */
    void keep(ServerLevel level, BlockPos pos, long ticks) {
        entries.computeIfPresent(pos, (at, entry) -> new Entry(entry.block, Math.max(entry.until, level.getGameTime() + ticks)));
        setDirty();
    }

    /** Before its time; only if it is still there. */
    void take(ServerLevel level, BlockPos pos) {
        Entry entry = entries.remove(pos);
        if (entry != null) {
            setDirty();
            if (level.getBlockState(pos).is(entry.block)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    public boolean has(BlockPos pos) {
        return entries.containsKey(pos);
    }

    public int size() {
        return entries.size();
    }

    void tick(ServerLevel level) {
        if (entries.isEmpty() || level.getGameTime() % 20 != 0) {
            return;
        }
        for (Iterator<Map.Entry<BlockPos, Entry>> all = entries.entrySet().iterator(); all.hasNext(); ) {
            var next = all.next();
            if (next.getValue().until <= level.getGameTime() && level.isLoaded(next.getKey())) {
                all.remove();
                setDirty();
                // Somebody may have cleaned it up and built something else here.
                if (level.getBlockState(next.getKey()).is(next.getValue().block)) {
                    level.setBlock(next.getKey(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    private static Litter load(ServerLevel level, CompoundTag tag) {
        Litter litter = new Litter();
        for (var element : tag.getList("Litter", 10)) {
            CompoundTag entry = (CompoundTag) element;
            BlockState state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), entry.getCompound("State"));
            litter.entries.put(BlockPos.of(entry.getLong("Pos")), new Entry(state.getBlock(), entry.getLong("Until")));
        }
        return litter;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        entries.forEach((pos, entry) -> {
            CompoundTag element = new CompoundTag();
            element.putLong("Pos", pos.asLong());
            element.put("State", NbtUtils.writeBlockState(entry.block.defaultBlockState()));
            element.putLong("Until", entry.until);
            list.add(element);
        });
        tag.put("Litter", list);
        return tag;
    }
}
