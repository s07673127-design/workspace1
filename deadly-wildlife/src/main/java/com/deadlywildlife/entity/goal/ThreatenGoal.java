package com.deadlywildlife.entity.goal;

import com.deadlywildlife.entity.DeadlyAnimal;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Warns a player who comes too close. Who steps back is safe; who stays or comes nearer is attacked. */
public final class ThreatenGoal extends Goal {
    private final DeadlyAnimal animal;
    @Nullable private Player player;
    private int patience;
    private int pause;

    public ThreatenGoal(DeadlyAnimal animal) {
        this.animal = animal;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (animal.getTarget() != null || animal.isFleeing() || !animal.isActive() || --pause > 0) {
            return false;
        }
        player = animal.level().getNearestPlayer(animal.getX(), animal.getY(), animal.getZ(), animal.species().radius, other -> disturbs((Player) other));
        return player != null;
    }

    private boolean disturbs(Player other) {
        return !other.isCreative() && !other.isSpectator() && other.isAlive() && animal.getSensing().hasLineOfSight(other);
    }

    @Override
    public boolean canContinueToUse() {
        return player != null && player.isAlive() && animal.getTarget() == null && disturbs(player)
                && animal.distanceTo(player) < animal.species().radius * 1.25;
    }

    @Override
    public void start() {
        patience = (int) (animal.species().warning * 20);
        animal.getNavigation().stop();
        animal.ambushing(false);
        animal.state(DeadlyAnimal.THREAT);
        animal.say("warn");
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        animal.getLookControl().setLookAt(player, 60, 40);
        animal.getNavigation().stop();
        double near = animal.distanceTo(player);
        double touch = Math.max(1.6, animal.species().radius / 3);
        // Sneaking shows respect: it takes twice as long until the patience is over.
        if (!player.isShiftKeyDown() || animal.tickCount % 2 == 0) {
            patience--;
        }
        if (animal.tickCount % 45 == 0) {
            animal.say("warn");
        }
        if (near < touch || patience <= 0) {
            animal.setTarget(player);
        }
    }

    @Override
    public void stop() {
        if (animal.state() == DeadlyAnimal.THREAT) {
            animal.state(DeadlyAnimal.IDLE);
        }
        pause = 30;
        player = null;
    }
}
