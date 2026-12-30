package com.livingvillages.village;

import com.livingvillages.config.VillageConfig;
import com.livingvillages.work.Job;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One village: its area, materials, known damage and current workers. Built from Minecraft's own points of interest
 * (beds, bells and workstations), which MCA Reborn uses too, so both kinds of village work the same way.
 */
public final class Village {
    private static final int MAX_DAMAGE = 4096;
    private static final int AREA_INTERVAL = 1200;

    private final VillageData data;
    private final int id;
    private final BlockPos center;
    private final Supplies supplies = new Supplies();
    private final WallPlan wall = new WallPlan(this);
    private final Map<Long, Damage> damage = new LinkedHashMap<>();
    /** Places where a player removed our work. They are never built again. */
    private final LongOpenHashSet declined = new LongOpenHashSet();

    private int minX;
    private int maxX;
    private int minZ;
    private int maxZ;

    private final Map<UUID, Job> jobs = new HashMap<>();
    private final EnumMap<Finding, List<BlockPos>> findings = new EnumMap<>(Finding.class);
    private final VillageScanner scanner = new VillageScanner(this);
    private List<BlockPos> places = List.of();
    private long nextArea;

    Village(VillageData data, int id, BlockPos center) {
        this.data = data;
        this.id = id;
        this.center = center.immutable();
        minX = center.getX() - 16;
        maxX = center.getX() + 16;
        minZ = center.getZ() - 16;
        maxZ = center.getZ() + 16;
        for (Finding f : Finding.values()) {
            findings.put(f, new ArrayList<>());
        }
    }

    /** Called about once per second while the village centre is loaded. */
    public void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (now >= nextArea) {
            nextArea = now + AREA_INTERVAL;
            updateArea(level);
        }
        if (supplies.refill(level.getDayTime() / 24000L)) {
            changed();
        }
        jobs.values().removeIf(job -> !job.isRunning());
        scanner.tick(level, VillageConfig.COLUMNS_PER_SECOND.get());
    }

    private void updateArea(ServerLevel level) {
        int radius = VillageConfig.RADIUS.get();
        List<BlockPos> found = level.getPoiManager()
                .getInSquare(type -> type.is(PoiTypeTags.VILLAGE), center, radius, PoiManager.Occupancy.ANY)
                .map(r -> r.getPos().immutable())
                .filter(p -> Math.abs(p.getY() - center.getY()) <= 32)
                .toList();
        places = found;
        if (found.isEmpty()) {
            return;
        }
        int x0 = center.getX() - 8;
        int x1 = center.getX() + 8;
        int z0 = center.getZ() - 8;
        int z1 = center.getZ() + 8;
        for (BlockPos p : found) {
            x0 = Math.min(x0, p.getX() - 8);
            x1 = Math.max(x1, p.getX() + 8);
            z0 = Math.min(z0, p.getZ() - 8);
            z1 = Math.max(z1, p.getZ() + 8);
        }
        x0 = Math.max(x0, center.getX() - radius);
        x1 = Math.min(x1, center.getX() + radius);
        z0 = Math.max(z0, center.getZ() - radius);
        z1 = Math.min(z1, center.getZ() + radius);
        if (x0 != minX || x1 != maxX || z0 != minZ || z1 != maxZ) {
            minX = x0;
            maxX = x1;
            minZ = z0;
            maxZ = z1;
            changed();
        }
    }

    public boolean contains(BlockPos pos, int margin) {
        return pos.getX() >= minX - margin && pos.getX() <= maxX + margin
                && pos.getZ() >= minZ - margin && pos.getZ() <= maxZ + margin
                && Math.abs(pos.getY() - center.getY()) <= 64;
    }

    /** Beds, bells and workstations. */
    public List<BlockPos> places() {
        return places;
    }

    public boolean nearPlace(BlockPos pos, int distance) {
        for (BlockPos p : places) {
            if (Math.abs(p.getX() - pos.getX()) <= distance && Math.abs(p.getZ() - pos.getZ()) <= distance
                    && Math.abs(p.getY() - pos.getY()) <= 8) {
                return true;
            }
        }
        return false;
    }

    // --- things to do -------------------------------------------------------------------------------------------

    void found(Finding kind, BlockPos pos) {
        List<BlockPos> list = findings.get(kind);
        if (list.size() < 256 && !list.contains(pos)) {
            list.add(pos.immutable());
        }
    }

    public boolean hasFinding(Finding kind) {
        return !findings.get(kind).isEmpty();
    }

    /** Takes the closest finding out of the list. */
    @Nullable
    public BlockPos takeFinding(Finding kind, BlockPos from, double range) {
        return takeNearest(findings.get(kind), from, range);
    }

    @Nullable
    private static BlockPos takeNearest(List<BlockPos> list, BlockPos from, double range) {
        int best = -1;
        double distance = range * range;
        for (int i = 0; i < list.size(); i++) {
            double d = list.get(i).distSqr(from);
            if (d <= distance) {
                distance = d;
                best = i;
            }
        }
        return best < 0 ? null : list.remove(best);
    }

    // --- damage -------------------------------------------------------------------------------------------------

    public void addDamage(BlockPos pos, Damage d) {
        if (damage.size() < MAX_DAMAGE && !declined.contains(pos.asLong())) {
            damage.putIfAbsent(pos.asLong(), d);
            changed();
        }
    }

    public void forgetDamage(BlockPos pos) {
        if (damage.remove(pos.asLong()) != null) {
            changed();
        }
    }

    @Nullable
    public Damage damageAt(BlockPos pos) {
        return damage.get(pos.asLong());
    }

    public int damageCount() {
        return damage.size();
    }

    public boolean hasDamage(long now, Predicate<Damage> filter) {
        long ready = now - VillageConfig.REPAIR_DELAY.get() * 20L;
        for (Damage d : damage.values()) {
            if (d.time() <= ready && filter.test(d)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The next block to restore: the lowest layer first, so nothing hangs in the air, and in it the closest one.
     * Entries that no longer make sense are dropped on the way.
     */
    @Nullable
    public BlockPos nextDamage(ServerLevel level, BlockPos from, Predicate<Damage> filter, LongOpenHashSet skip) {
        long ready = level.getGameTime() - VillageConfig.REPAIR_DELAY.get() * 20L;
        BlockPos best = null;
        double score = Double.MAX_VALUE;
        Iterator<Map.Entry<Long, Damage>> it = damage.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Damage> e = it.next();
            Damage d = e.getValue();
            if (d.time() > ready || !filter.test(d) || skip.contains(e.getKey().longValue())) {
                continue;
            }
            BlockPos pos = BlockPos.of(e.getKey());
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState now = level.getBlockState(pos);
            if (now.is(d.state().getBlock()) || !now.canBeReplaced() || data.isPlayerBlock(pos)) {
                it.remove();
                changed();
                continue;
            }
            double s = pos.getY() * 100000.0 + pos.distSqr(from);
            if (s < score) {
                score = s;
                best = pos;
            }
        }
        return best;
    }

    public void decline(BlockPos pos) {
        damage.remove(pos.asLong());
        if (declined.size() < MAX_DAMAGE && declined.add(pos.asLong())) {
            changed();
        }
    }

    public boolean isDeclined(BlockPos pos) {
        return declined.contains(pos.asLong());
    }

    // --- workers ------------------------------------------------------------------------------------------------

    public Map<UUID, Job> jobs() {
        return jobs;
    }

    public boolean hasRoomFor(boolean urgent) {
        jobs.values().removeIf(job -> !job.isRunning());
        int max = VillageConfig.MAX_WORKERS.get();
        return jobs.size() < (urgent || max == 1 ? max : max - 1);
    }

    // --- simple values -----------------------------------------------------------------------------------------

    public VillageData data() {
        return data;
    }

    public int id() {
        return id;
    }

    public BlockPos center() {
        return center;
    }

    public Supplies supplies() {
        return supplies;
    }

    public WallPlan wall() {
        return wall;
    }

    public int minX() {
        return minX;
    }

    public int maxX() {
        return maxX;
    }

    public int minZ() {
        return minZ;
    }

    public int maxZ() {
        return maxZ;
    }

    public void changed() {
        data.setDirty();
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Id", id);
        tag.put("Center", NbtUtils.writeBlockPos(center));
        tag.putIntArray("Area", new int[] {minX, maxX, minZ, maxZ});
        tag.put("Supplies", supplies.save());
        tag.put("Wall", wall.save());
        tag.putLongArray("Declined", declined.toLongArray());
        ListTag list = new ListTag();
        damage.forEach((pos, d) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("Pos", pos);
            c.put("State", NbtUtils.writeBlockState(d.state()));
            c.putString("Kind", d.kind().name());
            c.putLong("Time", d.time());
            list.add(c);
        });
        tag.put("Damage", list);
        return tag;
    }

    static Village load(VillageData data, ServerLevel level, CompoundTag tag) {
        Village v = new Village(data, tag.getInt("Id"), NbtUtils.readBlockPos(tag.getCompound("Center")));
        int[] area = tag.getIntArray("Area");
        if (area.length == 4) {
            v.minX = area[0];
            v.maxX = area[1];
            v.minZ = area[2];
            v.maxZ = area[3];
        }
        v.supplies.load(tag.getCompound("Supplies"));
        v.wall.load(tag.getCompound("Wall"));
        for (long l : tag.getLongArray("Declined")) {
            v.declined.add(l);
        }
        for (Tag t : tag.getList("Damage", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            BlockState state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), c.getCompound("State"));
            Damage.Kind kind;
            try {
                kind = Damage.Kind.valueOf(c.getString("Kind"));
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (!state.isAir()) {
                v.damage.put(c.getLong("Pos"), new Damage(state, kind, c.getLong("Time")));
            }
        }
        return v;
    }
}
