package com.civilizations.piglin;

import com.civilizations.citizen.Citizen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** What Blacksmiths and Miners can do for a player. */
public final class Crafts {
    private static final int ORE_RADIUS = 14;
    private static final List<Block> ORES = List.of(Blocks.ANCIENT_DEBRIS, Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE);

    private Crafts() {
    }

    /** One gold ingot for every started eighth of damage, 0 if there is nothing to repair. */
    public static int repairCost(ItemStack stack) {
        return stack.isDamageableItem() && stack.isDamaged() ? Mth.ceil(stack.getDamageValue() * 8.0F / stack.getMaxDamage()) : 0;
    }

    public static boolean repair(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        int cost = repairCost(stack);
        if (cost == 0 || player.getInventory().countItem(Items.GOLD_INGOT) < cost) {
            return false;
        }
        player.getInventory().clearOrCountMatchingItems(other -> other.is(Items.GOLD_INGOT), cost,
                player.inventoryMenu.getCraftSlots());
        stack.setDamageValue(0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.6F, 1.1F);
        return true;
    }

    /** Names the direction of the best ore around, ancient debris first. Runs once per question. */
    public static Component findOre(ServerPlayer player, Mob miner, Citizen citizen) {
        String prefix = "dialogue." + citizen.civilization().key() + ".";
        BlockPos center = miner.blockPosition();
        BlockPos best = null;
        int bestRank = Integer.MAX_VALUE;
        for (BlockPos pos : BlockPos.withinManhattan(center, ORE_RADIUS, ORE_RADIUS, ORE_RADIUS)) {
            if (miner.level().isLoaded(pos)) {
                int rank = rank(miner.level().getBlockState(pos));
                if (rank < bestRank) {
                    bestRank = rank;
                    best = pos.immutable();
                    if (rank == 0) {
                        break;
                    }
                }
            }
        }
        if (best == null) {
            return Component.translatable(prefix + "ore_none");
        }
        int dx = best.getX() - center.getX();
        int dz = best.getZ() - center.getZ();
        Direction direction = Direction.getNearest(dx, 0.0F, dz);
        return Component.translatable(prefix + "ore_found", miner.level().getBlockState(best).getBlock().getName(),
                Component.translatable("direction.civilizations." + direction.getName()),
                Math.max(Math.abs(dx), Math.abs(dz)), best.getY());
    }

    private static int rank(BlockState state) {
        int index = ORES.indexOf(state.getBlock());
        return index < 0 ? Integer.MAX_VALUE : index;
    }
}
