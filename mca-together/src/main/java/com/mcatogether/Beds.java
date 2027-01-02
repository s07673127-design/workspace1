package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Villagers without a bed stay awake all night. In the evening they look for a free one; the game itself brings them there. */
public final class Beds {
    private static final int REACH = 48;

    private Beds() {
    }

    static void tick(VillagerEntityMCA npc) {
        if ((npc.tickCount + npc.getId()) % 100 == 0 && npc.level().isNight() && Mca.isFree(npc) && Scenes.of(npc) == null
                && npc.getBrain().isActive(Activity.REST)) {
            find(npc);
        }
    }

    /** @return the new bed, or null if there is no need or no free bed */
    @Nullable
    public static BlockPos find(VillagerEntityMCA npc) {
        ServerLevel level = Mca.level(npc);
        PoiManager places = level.getPoiManager();
        GlobalPos home = npc.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
        if (home != null) {
            if (home.dimension() != level.dimension() || !level.isLoaded(home.pos()) || isFree(level, home.pos())) {
                return null;
            }
            // The bed is gone or somebody else sleeps in it.
            if (places.getType(home.pos()).filter(type -> type.is(PoiTypes.HOME)).isPresent()) {
                places.release(home.pos());
            }
            npc.getBrain().eraseMemory(MemoryModuleType.HOME);
        }
        BlockPos bed = places.take(type -> type.is(PoiTypes.HOME), (type, pos) -> level.isLoaded(pos) && isFree(level, pos), npc.blockPosition(), REACH).orElse(null);
        if (bed != null) {
            npc.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bed));
        }
        return bed;
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof BedBlock && !state.getValue(BedBlock.OCCUPIED);
    }
}
