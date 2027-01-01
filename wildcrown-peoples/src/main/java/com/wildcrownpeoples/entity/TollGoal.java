package com.wildcrownpeoples.entity;

import com.wildcrownpeoples.Config;
import com.wildcrownpeoples.Talk;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** The leader walks up to a player and asks for emeralds. Paid: peace. Refused, ran away or no answer: the group attacks. */
public final class TollGoal extends Goal {
    private static final double SEES = 16.0;
    private static final double LOSES = 28.0;

    private final Member leader;
    @Nullable
    private ServerPlayer player;
    private int price;
    private int patience;
    private boolean asked;
    private int look;

    TollGoal(Member leader) {
        this.leader = leader;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean matters(ServerPlayer other) {
        return other.isAlive() && !other.isCreative() && !other.isSpectator() && !leader.hasPeaceWith(other)
                && leader.level().getDifficulty() != Difficulty.PEACEFUL;
    }

    @Override
    public boolean canUse() {
        if (!leader.isLeader() || !leader.people().takesToll() || leader.getTarget() != null) {
            return false;
        }
        if (player == null && --look <= 0) {
            look = 10;
            for (var other : leader.level().players()) {
                if (other instanceof ServerPlayer server && matters(server) && other.distanceToSqr(leader) < SEES * SEES
                        && leader.getSensing().hasLineOfSight(other)) {
                    choose(server);
                    break;
                }
            }
        }
        return player != null;
    }

    private void choose(ServerPlayer next) {
        player = next;
        asked = false;
        int least = Config.TOLL_MIN.get();
        price = least + leader.getRandom().nextInt(Math.max(1, Config.TOLL_MAX.get() - least + 1));
        patience = Config.PATIENCE.get() * 20;
    }

    @Override
    public boolean canContinueToUse() {
        return player != null && leader.getTarget() == null && leader.isLeader();
    }

    @Override
    public void stop() {
        player = null;
        leader.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (player == null) {
            return;
        }
        if (!matters(player) || player.level() != leader.level()) {
            player = null;
            return;
        }
        leader.getLookControl().setLookAt(player, 30.0F, 30.0F);
        double distance = leader.distanceToSqr(player);
        if (distance > LOSES * LOSES) {
            if (asked) {
                attack("ran");
            } else {
                player = null;
            }
            return;
        }
        if (distance > 3.5 * 3.5) {
            if (leader.tickCount % 10 == 0) {
                leader.getNavigation().moveTo(player, 1.1);
            }
        } else {
            leader.getNavigation().stop();
            if (!asked) {
                ask(player);
            }
        }
        if (asked && --patience <= 0) {
            attack("late");
        }
    }

    /** Opens the window with the demand, also when the player clicks somebody of the group. */
    public void ask(ServerPlayer other) {
        if (!matters(other)) {
            return;
        }
        if (player != other) {
            choose(other);
        }
        asked = true;
        leader.playSound(SoundEvents.VILLAGER_TRADE, 1.0F, 0.7F);
        Talk.toll(other, leader, price);
    }

    public void answer(ServerPlayer other, boolean pays) {
        if (player != other || !asked || other.distanceToSqr(leader) > LOSES * LOSES) {
            return;
        }
        if (!pays) {
            attack("refused");
            return;
        }
        if (other.getInventory().countItem(Items.EMERALD) < price) {
            attack("poor");
            return;
        }
        other.getInventory().clearOrCountMatchingItems(stack -> stack.is(Items.EMERALD), price, other.inventoryMenu.getCraftSlots());
        other.containerMenu.broadcastChanges();
        ItemStack shown = new ItemStack(Items.EMERALD, Mth.clamp(price, 1, 64));
        leader.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, shown);
        leader.setDropChance(net.minecraft.world.entity.EquipmentSlot.OFFHAND, 1.0F);
        leader.makePeace(other, Member.peaceTicks());
        Talk.say(other, leader, "paid");
        player = null;
    }

    private void attack(String why) {
        ServerPlayer enemy = player;
        player = null;
        Talk.say(enemy, leader, why);
        leader.attackTogether(enemy);
    }

    public int price() {
        return price;
    }

    public boolean hasAsked() {
        return player != null && asked;
    }
}
