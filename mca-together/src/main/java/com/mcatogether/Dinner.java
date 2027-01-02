package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.MoveState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** An invitation to a meal at a table for two: to the tavern if need be, then the NPC cooks, waits at the chair, and both sit down. */
public final class Dinner {
    /** In the data of the NPC: they follow because of a dinner. */
    private static final String FOLLOWS = "McaTogetherDinner";
    private static final int TAVERN_FAR = 192;
    private static final int TABLE_FAR = 24;

    private static final Map<VillagerEntityMCA, Dinner> ALL = new WeakHashMap<>();

    private enum Phase {FOLLOW, COOK, WALK, WAIT}

    final VillagerEntityMCA npc;
    final ServerPlayer player;
    final Act act;
    private Phase phase = Phase.FOLLOW;
    private long until;
    @Nullable
    private BlockPos tavern;
    Table.Seat npcSeat;
    Table.Seat playerSeat;
    private ItemStack dish = ItemStack.EMPTY;

    private Dinner(VillagerEntityMCA npc, ServerPlayer player, Act act) {
        this.npc = npc;
        this.player = player;
        this.act = act;
    }

    @Nullable
    static Dinner of(VillagerEntityMCA npc) {
        return ALL.get(npc);
    }

    static boolean isReserved(VillagerEntityMCA npc, BlockPos chair) {
        for (Dinner dinner : ALL.values()) {
            if (dinner.npc != npc && dinner.npcSeat != null && dinner.npc.level() == npc.level() && (chair.equals(dinner.npcSeat.chair()) || chair.equals(dinner.playerSeat.chair()))) {
                return true;
            }
        }
        return false;
    }

    /** @return what speaks against it, or null */
    @Nullable
    public static String invite(ServerPlayer player, VillagerEntityMCA npc, Act act) {
        // Somebody who is just cooking for themselves, or on the way to the table with that, shares it.
        Scene cooks = Scenes.of(npc);
        ItemStack carried = Everyday.meal(npc);
        if (ALL.containsKey(npc) || carried == null && Everyday.isWalking(npc)) {
            return "busy";
        }
        for (Dinner other : java.util.List.copyOf(ALL.values())) {
            if (other.player == player) {
                other.stop();
            }
        }
        Dinner dinner = new Dinner(npc, player, act);
        if (dinner.sit()) {
            ALL.put(npc, dinner);
            Mca.say(npc, player, act == Act.TABLE_DINNER ? "table.yes.romantic" : "table.yes");
            if (cooks != null) {
                dinner.phase = Phase.COOK;
                cooks.dinner = dinner;
            } else if (carried != null) {
                Everyday.stop(npc);
                dinner.cooked(carried);
            } else {
                dinner.cook();
            }
            return null;
        }
        if (cooks != null || carried != null) {
            return "table";
        }
        BlockPos tavern = Shop.tavern(Mca.level(npc), npc.blockPosition(), TAVERN_FAR);
        if (tavern == null || tavern.distSqr(npc.blockPosition()) < 64) {
            return tavern == null ? "table" : "full";
        }
        dinner.tavern = tavern;
        dinner.until = npc.level().getGameTime() + 12000;
        ALL.put(npc, dinner);
        npc.getPersistentData().putUUID(FOLLOWS, player.getUUID());
        npc.getVillagerBrain().setMoveState(MoveState.FOLLOW, player);
        Vec3 way = Vec3.atCenterOf(tavern).subtract(npc.position());
        Mca.say(npc, player, "table.tavern", (int) way.horizontalDistance(),
                Component.translatable("chat.mcatogether.way." + Direction.getNearest(way.x, 0, way.z).getName()));
        return null;
    }

    /** Chooses the two chairs, if there are any that can be reached. */
    private boolean sit() {
        ServerLevel level = Mca.level(npc);
        int looked = 0;
        for (Table.Seat seat : TableErrand.seats(npc, TABLE_FAR, true)) {
            if (++looked > 6) {
                break;
            }
            if (Errand.reach(npc, Table.beside(level, seat)) != null) {
                npcSeat = seat;
                playerSeat = Table.opposite(level, seat);
                return playerSeat != null;
            }
        }
        return false;
    }

    private void cook() {
        phase = Phase.COOK;
        Scene scene = Kitchen.there() ? Kitchen.place(npc, this) : null;
        if (scene != null) {
            Scenes.start(scene);
        } else {
            cooked(Kitchen.there() ? Kitchen.dish(npc.getRandom().nextInt(8)) : Everyday.food(npc));
        }
    }

    void cooked(ItemStack what) {
        phase = Phase.WALK;
        dish = what;
        Everyday.walk(npc, new TableErrand(what, this));
    }

    /** At the chair, with the meal in the hand. */
    void ready(ItemStack what) {
        phase = Phase.WAIT;
        dish = what;
        until = npc.level().getGameTime() + 1800;
        Mca.say(npc, player, "table.ready");
    }

    void cancel(String why) {
        boolean here = ALL.get(npc) == this;
        stop();
        if (here && npc.isAlive() && !player.hasDisconnected() && player.level() == npc.level()) {
            Mca.say(npc, player, "table.no." + why);
        }
    }

    private void stop() {
        ALL.remove(npc, this);
        Everyday.stop(npc);
        Scene.giveBack(npc);
        follow(false);
    }

    private void follow(boolean on) {
        if (!on && npc.getPersistentData().contains(FOLLOWS)) {
            npc.getPersistentData().remove(FOLLOWS);
            npc.getVillagerBrain().setMoveState(MoveState.MOVE, player);
        }
    }

    static void tick(VillagerEntityMCA npc) {
        Dinner dinner = ALL.get(npc);
        if (dinner != null) {
            dinner.tick();
        } else if (npc.tickCount % 100 == 0 && npc.getPersistentData().contains(FOLLOWS)
                && npc.level().getPlayerByUUID(npc.getPersistentData().getUUID(FOLLOWS)) instanceof ServerPlayer player) {
            // The game was stopped on the way there.
            npc.getPersistentData().remove(FOLLOWS);
            npc.getVillagerBrain().setMoveState(MoveState.MOVE, player);
        }
    }

    private void tick() {
        ServerLevel level = Mca.level(npc);
        if (player.hasDisconnected() || !player.isAlive() || player.level() != level) {
            stop();
            return;
        }
        switch (phase) {
            case FOLLOW -> {
                if (level.getGameTime() > until) {
                    cancel("late");
                } else if (npc.tickCount % 20 == 0 && tavern != null && npc.onGround() && Mca.isFree(npc) && Scenes.of(npc) == null
                        && tavern.closerToCenterThan(npc.position(), 12) && tavern.closerToCenterThan(player.position(), 16)) {
                    if (sit()) {
                        follow(false);
                        Mca.say(npc, player, "table.here");
                        cook();
                    } else if (tavern.closerToCenterThan(npc.position(), 6)) {
                        cancel("full");
                    }
                }
            }
            case WAIT -> {
                if (!npcSeat.isThere(level) || !playerSeat.isThere(level)) {
                    cancel("table");
                } else if (!Mca.isFree(npc)) {
                    cancel("disturbed");
                } else if (level.getGameTime() > until) {
                    cancel("late");
                } else {
                    Mca.hold(npc);
                    Kitchen.carry(npc, dish);
                    npc.getLookControl().setLookAt(player);
                    Vec3 chair = playerSeat.at(level);
                    if (player.position().distanceToSqr(chair) < 10 && Scenes.of(player) == null && !player.isSleeping() && !player.isSpectator()) {
                        begin(level, chair);
                    }
                }
            }
            default -> {
            }
        }
    }

    private void begin(ServerLevel level, Vec3 chair) {
        ALL.remove(npc, this);
        Scene.giveBack(npc);
        Everyday.ate(npc);
        player.stopRiding();
        // A little from the side, so that they do not hide the other one from their own view.
        player.teleportTo(level, chair.x, chair.y, chair.z, playerSeat.yaw() + 48, 16);
        Scenes.start(Scene.table(act, player, npc, npcSeat, playerSeat, dish));
    }

    static void clear() {
        ALL.clear();
    }
}
