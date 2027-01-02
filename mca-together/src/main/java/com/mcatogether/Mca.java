package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/** All questions to Minecraft Comes Alive in one place. */
public final class Mca {
    private Mca() {
    }

    public static boolean isAdult(VillagerEntityMCA npc) {
        return npc.getAgeState() == AgeState.ADULT;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean isPartner(VillagerEntityMCA npc, Player player) {
        Optional partner = npc.getRelationships().getPartnerUUID();
        return isAdult(npc) && partner.isPresent() && partner.get().equals(player.getUUID());
    }

    public static boolean isFamily(VillagerEntityMCA npc, ServerPlayer player) {
        return npc.getRelationships().getFamilyEntry().isRelative(player.getUUID());
    }

    public static int hearts(VillagerEntityMCA npc, Player player) {
        return npc.getVillagerBrain().getMemoriesForPlayer(player).getHearts();
    }

    public static void reward(VillagerEntityMCA npc, ServerPlayer player, int hearts) {
        npc.getVillagerBrain().rewardHearts(player, hearts);
    }

    /** Free to begin something: not asleep, afraid, trading, riding or fighting. */
    public static boolean isFree(VillagerEntityMCA npc) {
        return npc.isAlive() && !npc.isSleeping() && !npc.isPassenger() && !npc.isVehicle() && npc.getTradingPlayer() == null
                && !npc.getVillagerBrain().isPanicking() && npc.getTarget() == null && npc.hurtTime == 0
                && npc.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).isEmpty();
    }

    /** The thoughts of a villager would otherwise make them walk away in the middle of it. */
    public static void hold(VillagerEntityMCA npc) {
        hold(npc, true);
    }

    static void hold(VillagerEntityMCA npc, boolean stands) {
        if (stands) {
            npc.getNavigation().stop();
        }
        npc.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        npc.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
        npc.getBrain().eraseMemory(MemoryModuleType.PATH);
    }

    static void say(VillagerEntityMCA npc, ServerPlayer player, String what, Object... with) {
        player.sendSystemMessage(Component.translatable("chat.mcatogether.says", npc.getDisplayName(), Component.translatable("chat.mcatogether." + what, with)));
    }

    static ServerLevel level(VillagerEntityMCA npc) {
        return (ServerLevel) npc.level();
    }

    /** Into the inventory, or at their feet if it is full. */
    static void give(ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
