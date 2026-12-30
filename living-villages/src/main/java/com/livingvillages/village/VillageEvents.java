package com.livingvillages.village;

import com.livingvillages.boat.BoatEscape;
import com.livingvillages.config.VillageConfig;
import com.livingvillages.network.VillageNetwork;
import com.livingvillages.work.HeldTool;
import com.livingvillages.work.VillageWorkGoal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Connects the game with the villages. All regular work is spread out; nothing here searches the world every tick. */
public final class VillageEvents {
    private static final int FIND_VILLAGE_PAUSE = 400;
    private static final String NEXT_LOOK = "LivingVillagesNextLook";

    /** Villagers in loaded chunks, so nobody has to search for them. */
    private static final Map<Level, Set<Villager>> VILLAGERS = new WeakHashMap<>();

    private VillageEvents() {
    }

    // --- villagers ----------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Villager villager)) {
            return;
        }
        HeldTool.restore(villager);
        if (goal(villager) == null) {
            villager.goalSelector.addGoal(VillageWorkGoal.PRIORITY, new VillageWorkGoal(villager));
        }
        VILLAGERS.computeIfAbsent(event.getLevel(), l -> Collections.newSetFromMap(new WeakHashMap<>())).add(villager);
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Villager villager) {
            Set<Villager> set = VILLAGERS.get(event.getLevel());
            if (set != null) {
                set.remove(villager);
            }
        }
    }

    @Nullable
    public static VillageWorkGoal goal(Villager villager) {
        return villager.goalSelector.getAvailableGoals().stream().map(w -> w.getGoal()).filter(VillageWorkGoal.class::isInstance)
                .map(VillageWorkGoal.class::cast).findFirst().orElse(null);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide && event.getEntity() instanceof Villager villager) {
            HeldTool.restore(villager);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Villager) {
            event.getDrops().removeIf(item -> HeldTool.isTool(item.getItem()));
        }
    }

    @SubscribeEvent
    public static void onTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Villager villager && event.getEntity() instanceof ServerPlayer player) {
            VillageWorkGoal goal = goal(villager);
            if (goal != null && goal.job() != null) {
                VillageNetwork.sendPose(player, villager, goal.job().pose(), goal.job().poseTarget());
            }
        }
    }

    // --- time ---------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        VillageData data = VillageData.get(level);
        for (Village village : List.copyOf(data.villages())) {
            if ((now + village.id() * 7L) % 20 == 0 && level.isLoaded(village.center()) && level.isPositionEntityTicking(village.center())) {
                village.tick(level);
            }
        }
        if (now % 20 != 10) {
            return;
        }
        Set<Villager> villagers = VILLAGERS.get(level);
        if (villagers == null) {
            return;
        }
        boolean searched = false;
        for (Villager v : new ArrayList<>(villagers)) {
            if (!v.isAlive() || v.level() != level) {
                continue;
            }
            BoatEscape.check(v, level);
            if (!searched && v.getPersistentData().getLong(NEXT_LOOK) <= now) {
                v.getPersistentData().putLong(NEXT_LOOK, now + FIND_VILLAGE_PAUSE);
                searched = findVillage(v, level, data);
            }
        }
    }

    /** Remembers the village a villager lives in. True when a search in the points of interest was needed. */
    private static boolean findVillage(Villager villager, ServerLevel level, VillageData data) {
        if (!VillageConfig.WORKERS.get() || data.at(villager.blockPosition(), 8) != null) {
            return false;
        }
        GlobalPos bell = villager.getBrain().getMemory(MemoryModuleType.MEETING_POINT).orElse(null);
        BlockPos center = bell != null && bell.dimension() == level.dimension() && bell.pos().closerThan(villager.blockPosition(), 64.0) ? bell.pos() : null;
        if (center == null) {
            center = level.getPoiManager().findClosest(t -> t.is(PoiTypes.MEETING), villager.blockPosition(), 48, PoiManager.Occupancy.ANY).orElse(null);
        }
        if (center == null) {
            // Without a bell, a few beds and workstations together are a village as well.
            List<BlockPos> places = level.getPoiManager().getInRange(t -> t.is(PoiTypeTags.VILLAGE), villager.blockPosition(), 32,
                    PoiManager.Occupancy.ANY).map(r -> r.getPos()).toList();
            if (places.size() < 3) {
                return true;
            }
            long x = 0;
            long y = 0;
            long z = 0;
            for (BlockPos p : places) {
                x += p.getX();
                y += p.getY();
                z += p.getZ();
            }
            center = new BlockPos((int) (x / places.size()), (int) (y / places.size()), (int) (z / places.size()));
        }
        BlockPos c = center;
        if (data.villages().stream().noneMatch(v -> v.center().closerThan(c, 48.0))) {
            data.create(c);
        }
        return true;
    }

    // --- blocks -------------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player)) {
            return;
        }
        VillageData data = VillageData.get(level);
        Village village = data.at(event.getPos(), 32);
        if (village == null) {
            return;
        }
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            multi.getReplacedBlockSnapshots().forEach(s -> playerPlaced(data, village, s.getPos()));
        } else {
            playerPlaced(data, village, event.getPos());
        }
    }

    private static void playerPlaced(VillageData data, Village village, BlockPos pos) {
        data.markPlayerBlock(pos);
        village.forgetDamage(pos);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        VillageData data = VillageData.get(level);
        BlockPos pos = event.getPos();
        Village village = data.at(pos, 32);
        if (village == null) {
            return;
        }
        if (data.isPlayerBlock(pos)) {
            data.unmarkPlayerBlock(pos);
            return;
        }
        BlockState state = event.getState();
        if (village.wall().covers(pos) || state.is(net.minecraft.world.level.block.Blocks.TORCH)) {
            // A player who takes down the wall or a torch wants it gone.
            village.decline(pos);
        } else if (state.is(ModTags.ROADS)) {
            village.addDamage(pos, new Damage(state, Damage.Kind.ROAD, level.getGameTime()));
        } else if (state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS) || state.is(BlockTags.FENCE_GATES)) {
            village.addDamage(pos, new Damage(state, Damage.Kind.STRUCTURE, level.getGameTime()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getAffectedBlocks().isEmpty()) {
            return;
        }
        VillageData data = VillageData.get(level);
        for (BlockPos pos : event.getAffectedBlocks()) {
            Village village = data.at(pos, 16);
            if (village == null) {
                continue;
            }
            if (data.isPlayerBlock(pos)) {
                data.unmarkPlayerBlock(pos);
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !level.getFluidState(pos).isEmpty() || state.hasBlockEntity() && !state.is(BlockTags.BEDS)
                    || state.is(ModTags.NEVER_RESTORED) || state.canBeReplaced()) {
                continue;
            }
            Damage.Kind kind = state.is(ModTags.ROADS) && !(state.getBlock() instanceof FallingBlock) ? Damage.Kind.ROAD
                    : state.is(ModTags.GROUND) || state.is(BlockTags.CROPS) || state.is(net.minecraft.world.level.block.Blocks.FARMLAND)
                    ? Damage.Kind.GROUND : Damage.Kind.STRUCTURE;
            village.addDamage(pos, new Damage(state, kind, level.getGameTime()));
        }
    }
}
