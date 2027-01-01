package com.mcatogether;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/** Who walked through an open door shuts it as soon as nobody stands in it any more. */
final class Doors {
    private static final Map<AbstractVillager, Map<BlockPos, Integer>> PASSED = new WeakHashMap<>();

    private Doors() {
    }

    static void tick(AbstractVillager villager) {
        if (villager.tickCount % 2 != 0) {
            return;
        }
        ServerLevel level = (ServerLevel) villager.level();
        BlockPos at = villager.blockPosition();
        if (isOpen(level.getBlockState(at))) {
            BlockPos door = level.getBlockState(at).getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? at.below() : at;
            PASSED.computeIfAbsent(villager, key -> new HashMap<>()).put(door, villager.tickCount);
        }
        Map<BlockPos, Integer> doors = PASSED.get(villager);
        if (doors == null) {
            return;
        }
        for (Iterator<Map.Entry<BlockPos, Integer>> all = doors.entrySet().iterator(); all.hasNext(); ) {
            var next = all.next();
            BlockPos door = next.getKey();
            BlockState state = level.getBlockState(door);
            // Closed by somebody else, or the villager was brought far away.
            if (!isOpen(state) || villager.tickCount - next.getValue() > 600) {
                all.remove();
                continue;
            }
            double far = villager.position().distanceTo(door.getCenter().subtract(0, 0.5, 0));
            if (far > 1.35 && level.getEntitiesOfClass(LivingEntity.class, new AABB(door).expandTowards(0, 1, 0).inflate(0.45, 0, 0.45)).isEmpty()) {
                all.remove();
                ((DoorBlock) state.getBlock()).setOpen(villager, level, state, door, false);
                if (far < 4) {
                    villager.swing(InteractionHand.MAIN_HAND);
                }
            }
        }
        if (doors.isEmpty()) {
            PASSED.remove(villager);
        }
    }

    private static boolean isOpen(BlockState state) {
        return state.getBlock() instanceof DoorBlock door && door.type().canOpenByHand() && state.getValue(DoorBlock.OPEN);
    }
}
