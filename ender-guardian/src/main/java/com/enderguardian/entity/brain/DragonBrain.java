package com.enderguardian.entity.brain;

import com.enderguardian.entity.GuardianDragon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Picks what she does: war cry, void rescue, rides, naps, protection, healing, games, conversation, dance, meals, company, in this order. */
public final class DragonBrain {
    private final GuardianDragon dragon;
    private final WarCry warCry;
    private final Rescue rescue;
    private final Ride ride;
    private final Rest rest;
    private final Play play;
    private final Meal meal;
    private final Heal heal;
    private final Converse converse;
    private final Feeding feeding;
    private final Companion companion;
    private final List<Behaviour> behaviours;
    @Nullable
    private Behaviour running;

    public DragonBrain(GuardianDragon dragon) {
        this.dragon = dragon;
        warCry = new WarCry(dragon);
        rescue = new Rescue(dragon);
        ride = new Ride(dragon);
        rest = new Rest(dragon);
        play = new Play(dragon);
        meal = new Meal(dragon);
        heal = new Heal(dragon);
        feeding = new Feeding(dragon);
        converse = new Converse(dragon);
        companion = new Companion(dragon);
        behaviours = List.of(warCry, rescue, ride, rest, new Protect(dragon), heal, feeding, play, converse, new Dance(dragon), meal, companion);
    }

    public void tick() {
        for (Behaviour behaviour : behaviours) {
            if (behaviour.wantsToRun()) {
                if (behaviour != running) {
                    if (running != null) {
                        running.stop();
                    }
                    running = behaviour;
                    behaviour.start();
                }
                behaviour.tick();
                return;
            }
        }
        if (running != null) {
            running.stop();
            running = null;
        }
    }

    /** Players in her world, not spectators, nearest first. */
    List<ServerPlayer> nearby(double distance) {
        return ((ServerLevel) dragon.level()).players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator() && player.distanceTo(dragon) < distance)
                .sorted(Comparator.comparingDouble(dragon::distanceToSqr)).toList();
    }

    public WarCry warCry() {
        return warCry;
    }

    public Rescue rescue() {
        return rescue;
    }

    /** Sneaking does not open her claws in the middle of a rescue, otherwise she lets go as soon as it is safe. */
    public boolean letsGo(ServerPlayer player) {
        if (rescue.isSaving(player)) {
            return false;
        }
        for (Carrier carrier : List.of(ride, rest, play)) {
            if (carrier.holds(player)) {
                if (player.isShiftKeyDown()) {
                    carrier.onSneak();
                    return false;
                }
                return true;
            }
        }
        return true;
    }

    /** Before she disappears or the player leaves the game. */
    public void releaseAll() {
        rescue.finish();
        ride.finish();
        rest.finish();
        play.finish();
    }

    public void onLogout(ServerPlayer leaving) {
        rescue.onLogout(leaving);
        for (Carrier carrier : List.of(ride, rest, play)) {
            if (carrier.player == leaving) {
                carrier.finish();
            }
        }
    }

    public void ride(ServerPlayer player) {
        ride.begin(player);
    }

    public Rest rest() {
        return rest;
    }

    public Feeding feeding() {
        return feeding;
    }

    public Play play() {
        return play;
    }

    /** For tests: whatever she would do some time later, now. */
    public boolean eatNow() {
        return meal.begin();
    }

    /** The player asked for it, it is not an emergency. */
    public void requestHeal(ServerPlayer player) {
        heal.request(player);
    }

    public void sleep(ServerPlayer player) {
        companion.sleep(player);
    }

    public boolean isSleeping() {
        return companion.isSleeping();
    }

    /** The player called her. */
    public void comeTo(ServerPlayer player) {
        companion.comeTo(player);
    }
}
