package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The way to a free chair at a table, with the meal in the hand. */
final class TableErrand extends Errand {
    final ItemStack dish;
    /** Of an invitation: the chair is already chosen. */
    @Nullable
    private final Dinner dinner;
    @Nullable
    Table.Seat seat;

    TableErrand(ItemStack dish, @Nullable Dinner dinner) {
        super(Act.DINE);
        this.dish = dish;
        this.dinner = dinner;
    }

    boolean isAlone() {
        return dinner == null;
    }

    @Override
    @Nullable
    protected Path find(VillagerEntityMCA npc) {
        ServerLevel level = Mca.level(npc);
        List<Table.Seat> seats = dinner != null ? List.of(dinner.npcSeat) : seats(npc, FAR, false);
        List<BlockPos> places = new ArrayList<>();
        for (Table.Seat each : seats) {
            if (places.size() >= 16) {
                break;
            }
            for (BlockPos place : Table.beside(level, each)) {
                if (!useless.contains(place)) {
                    places.add(place);
                }
            }
        }
        Path path = reach(npc, places);
        seat = path == null ? null : seats.stream().filter(each -> each.chair().distManhattan(path.getTarget()) == 1
                && !path.getTarget().equals(each.chair().relative(each.looks()))).findFirst().orElse(null);
        return seat == null ? null : path;
    }

    /** Free chairs, nearest first; for two only those with another free one on the other side. */
    static List<Table.Seat> seats(VillagerEntityMCA npc, int far, boolean two) {
        ServerLevel level = Mca.level(npc);
        List<Table.Seat> seats = new ArrayList<>();
        for (BlockPos pos : blocks(npc, far, state -> state.is(Table.CHAIRS), pos -> true)) {
            Table.Seat seat = Table.seat(level, pos);
            if (seat == null || !Table.isFree(level, seat, npc)) {
                continue;
            }
            Table.Seat other = two ? Table.opposite(level, seat) : null;
            if (!two || other != null && Table.isFree(level, other, npc)) {
                seats.add(seat);
            }
            if (seats.size() >= 24) {
                break;
            }
        }
        return seats;
    }

    @Override
    Step tick(VillagerEntityMCA npc) {
        Kitchen.carry(npc, dish);
        return super.tick(npc);
    }

    @Override
    void there(VillagerEntityMCA npc) {
        if (dinner != null) {
            dinner.ready(dish);
        } else if (seat != null && seat.isThere(Mca.level(npc)) && Table.isFree(Mca.level(npc), seat, npc)) {
            Scenes.start(Scene.table(Act.DINE, null, npc, seat, null, dish));
        } else {
            lost(npc);
        }
    }

    /** No chair: then standing, as before. */
    @Override
    void lost(VillagerEntityMCA npc) {
        if (dinner != null) {
            dinner.cancel("table");
        } else {
            Scene.giveBack(npc);
            if (Scenes.of(npc) == null && Mca.isFree(npc)) {
                Everyday.eatStanding(npc, dish);
            }
        }
    }
}
