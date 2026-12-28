package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import com.enderguardian.world.SafeSpots;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** Fights whatever hunts an ally. Endermen are her people: she calms them instead. */
public final class Protect implements Behaviour {
    private static final double SIGHT = 24.0;
    private static final int BITE_INTERVAL = 26;
    private static final int SHIELD_TIME = 90;
    private static final int GIVE_UP = 200;

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer player;
    @Nullable
    private Mob target;
    private int bitePause;
    private int shield;
    private int chase;
    private boolean fought;

    Protect(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    /** Living creatures that hunt this player right now, nearest first. */
    public static List<Mob> threats(ServerPlayer player, double distance) {
        return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(distance),
                        mob -> mob.isAlive() && mob.getTarget() == player && !(mob instanceof GuardianDragon)).stream()
                .sorted(Comparator.comparingDouble(player::distanceToSqr)).toList();
    }

    @Override
    public boolean wantsToRun() {
        if (bitePause > 0) {
            bitePause--;
        }
        if (shield > 0 && player != null && player.isAlive()) {
            return true;
        }
        if (target != null && (!target.isAlive() || player == null || !player.isAlive() || !isHostile(target, player)
                || target.distanceTo(player) > SIGHT * 1.5 || chase > GIVE_UP)) {
            target = null;
        }
        if (target == null && dragon.tickCount % 8 == 0) {
            choose();
        }
        return target != null;
    }

    /** Whoever was bitten turns against her, and that does not end the fight. */
    private boolean isHostile(Mob mob, ServerPlayer friend) {
        return mob.getTarget() == friend || mob.getTarget() == dragon;
    }

    private void choose() {
        for (ServerPlayer candidate : dragon.brain().nearby(80.0)) {
            TrustLevel level = GuardianData.of(candidate).level();
            if (!level.atLeast(TrustLevel.ALLY) || candidate.isCreative()) {
                continue;
            }
            List<Mob> threats = threats(candidate, SIGHT);
            for (Mob threat : threats) {
                if (threat instanceof EnderMan enderman) {
                    enderman.setTarget(null);
                    enderman.stopBeingAngry();
                    dragon.level().broadcastEntityEvent(enderman, (byte) 46);
                }
            }
            threats = threats.stream().filter(threat -> !(threat instanceof EnderMan)).toList();
            if (threats.isEmpty()) {
                threats = dragon.level().getEntitiesOfClass(Mob.class, candidate.getBoundingBox().inflate(SIGHT),
                        mob -> mob.isAlive() && mob.getTarget() == dragon && !(mob instanceof EnderMan));
            }
            if (threats.isEmpty()) {
                continue;
            }
            player = candidate;
            boolean surrounded = threats.stream().filter(threat -> threat.distanceTo(candidate) < 7.0F).count() >= 3
                    || candidate.getHealth() < candidate.getMaxHealth() * 0.3F;
            if (surrounded && level.atLeast(TrustLevel.GUARDIAN) && GuardianData.of(candidate).tryCooldown("shield",
                    candidate.level().getGameTime(), ServerConfig.SHIELD_COOLDOWN.get())) {
                shield = SHIELD_TIME;
                Voice.warn(candidate, "shield", 0);
            } else {
                target = threats.get(0);
                chase = 0;
                Voice.warn(candidate, "protect", 45);
            }
            return;
        }
    }

    @Override
    public void start() {
        fought = false;
    }

    @Override
    public void tick() {
        dragon.feel(Emotion.PROTECTIVE, 40);
        if (shield > 0 && player != null) {
            cover(player);
        } else if (target != null) {
            hunt(target);
        }
    }

    private void hunt(Mob prey) {
        chase++;
        dragon.lookAt(prey);
        Vec3 away = Spots.from(prey, dragon).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        // The body stops where the jaws reach the prey.
        Vec3 place = prey.position().add(away.scale(4.6)).add(0.0, -1.6, 0.0);
        double ground = dragon.standingHeight(place.x, place.z);
        if (ground > place.y && ground < prey.getY() + 4.0) {
            place = new Vec3(place.x, ground, place.z);
        }
        // She swoops down on the prey from above, and not through whoever stands in between.
        boolean far = place.subtract(dragon.position()).horizontalDistance() > 7.0;
        dragon.flyTo(far ? place.add(0.0, 6.0, 0.0) : place, 1.3, 0.2, true);
        if (dragon.velocity().horizontalDistance() < 0.4) {
            dragon.turn(null, 12.0F);
        }
        double reach = dragon.position().distanceTo(place);
        if (reach < 3.0 && bitePause == 0) {
            bitePause = BITE_INTERVAL;
            fought = true;
            dragon.act(DragonAction.BITE, 10);
            dragon.playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.0F, 1.3F);
            prey.hurt(dragon.damageSources().mobAttack(dragon), ServerConfig.BITE_DAMAGE.get().floatValue());
            prey.knockback(0.8, dragon.getX() - prey.getX(), dragon.getZ() - prey.getZ());
        }
    }

    /** Stands over the player with both wings around them. Attacks still get through, but weaker. */
    private void cover(ServerPlayer friend) {
        shield--;
        dragon.lookAt(friend);
        Vec3 spot = Spots.beside(dragon, friend, Spots.from(friend, dragon), 4.2);
        dragon.landAt(spot, 1.2);
        if (dragon.distanceTo(friend) < 8.0F) {
            if (dragon.action() != DragonAction.SHIELD) {
                dragon.act(DragonAction.SHIELD, shield + 1);
                for (Mob mob : threats(friend, 6.0)) {
                    mob.knockback(1.6, friend.getX() - mob.getX(), friend.getZ() - mob.getZ());
                }
            }
            SafeSpots.shield(friend, 10);
            if (shield % 5 == 0) {
                for (int i = 0; i < 12; i++) {
                    double angle = Math.PI * i / 6.0;
                    friend.serverLevel().sendParticles(ParticleTypes.PORTAL, friend.getX() + Math.cos(angle) * 2.2, friend.getY() + 0.4,
                            friend.getZ() + Math.sin(angle) * 2.2, 1, 0.0, 0.4, 0.0, 0.1);
                }
            }
        }
        fought = true;
    }

    @Override
    public void stop() {
        if (dragon.action() == DragonAction.SHIELD) {
            dragon.act(DragonAction.NONE, 0);
        }
        shield = 0;
        target = null;
        if (fought && player != null && player.isAlive() && threats(player, SIGHT).isEmpty()) {
            Voice.remark(player, "protect_done", 120);
        }
        player = null;
    }
}
