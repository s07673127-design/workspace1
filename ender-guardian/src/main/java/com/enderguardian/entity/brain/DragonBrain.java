package com.enderguardian.entity.brain;

import com.enderguardian.entity.GuardianDragon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Picks what she does: war cry, void rescue, protection, healing, conversation, company, in this order. */
public final class DragonBrain {
    private final GuardianDragon dragon;
    private final WarCry warCry;
    private final Rescue rescue;
    private final Heal heal;
    private final Converse converse;
    private final Companion companion;
    private final List<Behaviour> behaviours;
    @Nullable
    private Behaviour running;

    public DragonBrain(GuardianDragon dragon) {
        this.dragon = dragon;
        warCry = new WarCry(dragon);
        rescue = new Rescue(dragon);
        heal = new Heal(dragon);
        converse = new Converse(dragon);
        companion = new Companion(dragon);
        behaviours = List.of(warCry, rescue, new Protect(dragon), heal, converse, companion);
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
