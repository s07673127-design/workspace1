package com.enderguardian.entity.brain;

import com.enderguardian.EnderGuardian;
import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import com.enderguardian.world.DragonManager;
import com.enderguardian.world.SafeSpots;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Catches a player who falls into the void with her front limbs and teleports with them to the End island they came from. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class Rescue implements Behaviour {
    private static final String COOLDOWN = "rescue";
    private static final int APPROACH_LIMIT = 160;
    private static final int CARRY_LIMIT = 500;
    private static final int HOLD_TIME = 70;
    private static final int GAZE_TIME = 90;
    private static final double FLIGHT_SPEED = 3.2;
    private static final int CHARGE = 24;
    private static final double LIFT = 5.0;

    private enum Phase { APPROACH, HOLD, LOWER, GAZE }

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer player;
    private Phase phase = Phase.APPROACH;
    private int time;
    private int carried;
    private Vec3 safe = Vec3.ZERO;
    @Nullable
    private Vec3 seat;

    Rescue(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    /** Falls into the void, is trusted enough and was not caught a moment ago. */
    public static boolean isNeeded(ServerPlayer player) {
        if (!ServerConfig.VOID_RESCUE.get() || !player.isAlive() || !SafeSpots.isFallingIntoVoid(player)) {
            return false;
        }
        PlayerRecord record = GuardianData.of(player);
        return record.level().atLeast(TrustLevel.GUARDIAN) && record.isReady(COOLDOWN, player.level().getGameTime());
    }

    public boolean isSaving(ServerPlayer other) {
        return player == other && phase != Phase.GAZE;
    }

    @Override
    public boolean wantsToRun() {
        if (player == null && !dragon.isVehicle()) {
            for (ServerPlayer candidate : dragon.brain().nearby(96.0)) {
                if (isNeeded(candidate)) {
                    player = candidate;
                    phase = Phase.APPROACH;
                    time = carried = 0;
                    break;
                }
            }
        } else if (player != null && (player.isRemoved() || !player.isAlive() || player.level() != dragon.level())) {
            finish();
        }
        return player != null;
    }

    @Override
    public void start() {
        if (player != null) {
            dragon.lookAtFor(player, 40);
            dragon.feel(Emotion.PROTECTIVE, 200);
            dragon.act(DragonAction.REACH, APPROACH_LIMIT);
        }
    }

    @Override
    public void tick() {
        ServerPlayer saved = player;
        if (saved == null) {
            return;
        }
        time++;
        if (phase != Phase.GAZE) {
            dragon.lookAtFor(saved, 5);
        }
        if (phase == Phase.APPROACH) {
            approach(saved);
            return;
        }
        if (phase != Phase.GAZE) {
            // Something else took the player away, or this lasts far too long.
            if (saved.getVehicle() != dragon) {
                finish();
                return;
            }
            if (++carried > CARRY_LIMIT) {
                putDown(saved);
                return;
            }
        }
        switch (phase) {
            case HOLD -> {
                // The fall is caught softly: the speed fades out, then she beats her wings and hangs still.
                dragon.setVelocity(dragon.velocity().scale(0.80));
                dragon.setPos(dragon.position().add(dragon.velocity()));
                if (time == HOLD_TIME - 45) {
                    Voice.queue(saved, "rescue_port");
                }
                if (time >= HOLD_TIME - CHARGE) {
                    portal(saved, 6);
                }
                if (time >= HOLD_TIME) {
                    blink(saved);
                    next(Phase.LOWER);
                }
            }
            case LOWER -> {
                Vec3 place = seat(safe);
                dragon.flyTo(place, 0.4, 0.14, false);
                if (dragon.position().distanceTo(place) < 0.35 || time > 100) {
                    putDown(saved);
                }
            }
            default -> gaze(saved);
        }
    }

    /** Both vanish from the void and appear a few blocks above solid ground, the player still between her front limbs. */
    private void blink(ServerPlayer saved) {
        safe = SafeSpots.confirm(saved, safe);
        saved.serverLevel().getChunk(BlockPos.containing(safe));
        saved.level().playSound(null, dragon.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.5F, 0.6F);
        dragon.blinkTo(seat(safe).add(0.0, LIFT, 0.0));
        saved.serverLevel().getChunkSource().move(saved);
        saved.level().playSound(null, dragon.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.5F, 0.6F);
        portal(saved, 90);
    }

    private static void portal(ServerPlayer saved, int amount) {
        saved.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, saved.getX(), saved.getY() + 1.0, saved.getZ(), amount, 1.4, 1.6, 1.4, 0.06);
    }

    /** Where she has to be so that the held player is at the given place. */
    private Vec3 seat(Vec3 feet) {
        return feet.subtract(dragon.holdOffset());
    }

    private void approach(ServerPlayer saved) {
        if (time > APPROACH_LIMIT || time > 10 && !SafeSpots.isFallingIntoVoid(saved)) {
            finish();
            return;
        }
        Vec3 fall = SafeSpots.velocity(saved);
        Vec3 hold = dragon.position().add(dragon.holdOffset());
        Vec3 to = saved.position().add(fall).subtract(hold);
        double distance = to.length();
        if (distance < 4.0) {
            seize(saved, fall);
            return;
        }
        Vec3 wanted = fall.add(to.normalize().scale(Math.min(FLIGHT_SPEED, distance * 0.35)));
        dragon.setVelocity(dragon.velocity().lerp(wanted, 0.35));
        dragon.turn(to, 18.0F);
        dragon.setPos(dragon.position().add(dragon.velocity()));
    }

    private void seize(ServerPlayer saved, Vec3 fall) {
        saved.stopFallFlying();
        saved.stopUsingItem();
        if (!saved.startRiding(dragon, true)) {
            finish();
            return;
        }
        safe = SafeSpots.lastSafe(saved);
        dragon.setVelocity(new Vec3(dragon.velocity().x * 0.4, Mth.clamp(fall.y, -2.5, 0.0), dragon.velocity().z * 0.4));
        dragon.act(DragonAction.HOLD, CARRY_LIMIT);
        PlayerRecord record = GuardianData.of(saved);
        record.setFlag(PlayerRecord.RESCUED);
        record.startCooldown(COOLDOWN, saved.level().getGameTime(), ServerConfig.RESCUE_COOLDOWN.get());
        GuardianData.changed(saved);
        Voice.say(saved, "rescue_catch");
        next(Phase.HOLD);
    }

    private void putDown(ServerPlayer saved) {
        safe = SafeSpots.confirm(saved, safe);
        release(saved);
        dragon.act(DragonAction.GAZE, GAZE_TIME);
        dragon.feel(Emotion.HAPPY, GAZE_TIME);
        Vec3 behind = Vec3.directionFromRotation(0.0F, dragon.getYRot()).scale(-1.0);
        seat = Spots.beside(dragon, saved, behind, 8.8);
        next(Phase.GAZE);
        SafeSpots.protect(saved, 60);
    }

    /** The scene ends face to face. */
    private void gaze(ServerPlayer saved) {
        dragon.lookAtFor(saved, 5);
        if (seat != null) {
            dragon.landAt(seat, 0.45);
            dragon.turn(null, 8.0F);
        }
        if (time == 30) {
            Voice.say(saved, "rescue_place");
            saved.serverLevel().sendParticles(ParticleTypes.PORTAL, saved.getX(), saved.getY() + 1.0, saved.getZ(), 30, 0.5, 0.8, 0.5, 0.2);
        }
        if (time > GAZE_TIME) {
            finish();
        }
    }

    private void release(ServerPlayer saved) {
        phase = Phase.GAZE;
        dragon.setDismountAt(safe);
        saved.stopRiding();
        saved.teleportTo(safe.x, safe.y, safe.z);
        saved.fallDistance = 0.0F;
        dragon.setDismountAt(null);
    }

    private void next(Phase next) {
        phase = next;
        time = 0;
    }

    /** Ends in every state without leaving the player in the air. */
    public void finish() {
        ServerPlayer saved = player;
        if (saved != null && saved.getVehicle() == dragon) {
            safe = SafeSpots.confirm(saved, safe);
            release(saved);
        }
        player = null;
        dragon.act(DragonAction.NONE, 0);
    }

    @Override
    public void stop() {
        finish();
    }

    /** Before the player is saved, so that they are not stored together with her. */
    public void onLogout(ServerPlayer leaving) {
        if (player == leaving) {
            finish();
        }
    }

    /** Sneaking, see {@link DragonBrain#letsGo}. */
    @SubscribeEvent
    public static void onDismount(EntityMountEvent event) {
        if (event.isDismounting() && !event.getLevel().isClientSide && event.getEntityBeingMounted() instanceof GuardianDragon dragon
                && !dragon.isRemoved() && event.getEntityMounting() instanceof ServerPlayer player && player.isAlive() && !player.isRemoved()
                && !dragon.brain().letsGo(player)) {
            event.setCanceled(true);
        }
    }

    /** Nothing, not even the void, hurts somebody she holds or is about to catch. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && (SafeSpots.isProtected(player) || player.getVehicle() instanceof GuardianDragon
                || DragonManager.isBeingSaved(player))) {
            event.setCanceled(true);
        }
    }
}
