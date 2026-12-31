package com.wildcrowntweaks.creeper;

import com.wildcrowntweaks.Config;
import com.wildcrowntweaks.WildcrownTweaks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Creeper;

import java.util.Comparator;
import java.util.EnumSet;

/** By day two creepers walk to each other, hop face to face in turns with hearts above them. Babies are optional. */
final class CourtshipGoal extends Goal {
    private static final double SIGHT = 10.0D;
    private static final double CLOSE = 2.0D;
    private static final int HOP_TICKS = 12;
    private static final int HOPS = 10;
    private static final int LONGEST = 600;

    private final Creeper creeper;
    private Creeper partner;
    /** The goal of the partner, once both agree. */
    private boolean leads;
    private int together;
    private int ticks;

    CourtshipGoal(Creeper creeper) {
        this.creeper = creeper;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (partner == null && creeper.getRandom().nextInt(reducedTickDelay(100)) == 0 && mayStart()) {
            find();
        }
        return partner != null && fits();
    }

    private boolean mayStart() {
        return Config.CREEPER_FAMILIES.get() && CreeperEvents.isDay(creeper.level()) && CreeperEvents.isReady(creeper)
                && creeper.level().getEntitiesOfClass(Creeper.class, creeper.getBoundingBox().inflate(32.0D)).size() < Config.CREEPERS_NEARBY.get();
    }

    private void find() {
        creeper.level().getEntitiesOfClass(Creeper.class, creeper.getBoundingBox().inflate(SIGHT, 4.0D, SIGHT),
                        other -> other != creeper && !(other instanceof BabyCreeper) && CreeperEvents.isReady(other) && creeper.hasLineOfSight(other))
                .stream().sorted(Comparator.comparingDouble(creeper::distanceToSqr)).filter(this::canReach).filter(this::ask).findFirst();
    }

    /** Not one behind a window or a fence. */
    private boolean canReach(Creeper other) {
        var path = creeper.getNavigation().createPath(other, 1);
        return path != null && path.canReach();
    }

    private boolean ask(Creeper other) {
        for (var wrapped : other.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof CourtshipGoal goal && goal.partner == null) {
                goal.partner = creeper;
                goal.leads = false;
                partner = other;
                leads = true;
                return true;
            }
        }
        return false;
    }

    private boolean fits() {
        boolean fits = CreeperEvents.isDay(creeper.level()) && CreeperEvents.isReady(creeper) && CreeperEvents.isReady(partner)
                && creeper.distanceToSqr(partner) < 4.0D * SIGHT * SIGHT;
        if (!fits) {
            partner = null;
        }
        return fits;
    }

    @Override
    public boolean canContinueToUse() {
        return partner != null && ticks < LONGEST && fits();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        ticks = 0;
        together = 0;
    }

    @Override
    public void stop() {
        partner = null;
        creeper.getNavigation().stop();
    }

    @Override
    public void tick() {
        ticks++;
        creeper.getLookControl().setLookAt(partner, 30.0F, 30.0F);
        if (creeper.distanceToSqr(partner) > CLOSE * CLOSE) {
            if (ticks % 10 == 1) {
                creeper.getNavigation().moveTo(partner, 0.9D);
            }
            return;
        }
        creeper.getNavigation().stop();
        together++;
        // The two take turns.
        if (together % (2 * HOP_TICKS) == (leads ? 0 : HOP_TICKS) && creeper.onGround()) {
            creeper.getJumpControl().jump();
            hearts(creeper, 1);
        }
        if (leads && together >= HOPS * HOP_TICKS) {
            finish();
        }
    }

    private void finish() {
        CreeperEvents.pause(creeper);
        CreeperEvents.pause(partner);
        hearts(creeper, 4);
        hearts(partner, 4);
        if (Config.CREEPER_BABIES.get()) {
            baby();
        }
    }

    private void baby() {
        ServerLevel level = (ServerLevel) creeper.level();
        BabyCreeper baby = WildcrownTweaks.BABY_CREEPER.get().create(level);
        if (baby != null) {
            baby.moveTo((creeper.getX() + partner.getX()) / 2.0D, creeper.getY(), (creeper.getZ() + partner.getZ()) / 2.0D, creeper.getYRot(), 0.0F);
            level.addFreshEntity(baby);
            hearts(baby, 7);
            baby.playSound(SoundEvents.CHICKEN_EGG, 1.0F, 1.2F);
        }
    }

    private static void hearts(Creeper creeper, int count) {
        ((ServerLevel) creeper.level()).sendParticles(ParticleTypes.HEART, creeper.getX(), creeper.getY() + creeper.getBbHeight() + 0.3D,
                creeper.getZ(), count, 0.3D, 0.2D, 0.3D, 0.02D);
    }
}
