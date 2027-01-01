package com.wildcrownpeoples.quest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.BonemealEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Watches what a player does for the quest they have. */
public final class QuestEvents {
    private QuestEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Quests.progress(player, Quest.Kind.PLANT, new ItemStack(event.getPlacedBlock().getBlock()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBaby(BabyEntitySpawnEvent event) {
        if (event.getCausedByPlayer() instanceof ServerPlayer player) {
            Quests.progress(player, Quest.Kind.BREED, ItemStack.EMPTY);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBonemeal(BonemealEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getBlock().getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock plant
                && plant.isValidBonemealTarget(event.getLevel(), event.getPos(), event.getBlock(), false)) {
            Quests.progress(player, Quest.Kind.GROW, ItemStack.EMPTY);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && (event.getEntity() instanceof Enemy || event.getEntity().getMobType() == MobType.UNDEAD)) {
            Quests.progress(player, Quest.Kind.SLAY, ItemStack.EMPTY);
        }
    }
}
