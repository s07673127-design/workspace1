package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.Licks;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Comes to somebody who is wounded, lowers her head and licks them: once for a scratch, three times if it is serious. */
final class Heal implements Behaviour {
    private static final String COOLDOWN = "lick";
    /** From here her tongue reaches the face, and her own face can still be seen. */
    private static final double DISTANCE = 9.0;
    private static final float SCRATCH = 2.0F;
    private static final float SCRATCH_HEALTH = 4.0F;
    private static final int APPROACH_LIMIT = 300;
    private static final int CALM_SECONDS = 6;

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer player;
    @Nullable
    private Vec3 spot;
    private DragonAction action = DragonAction.LICK;
    private int time;
    private int waited;

    Heal(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    /** At any time, even without a scratch. */
    void request(ServerPlayer asking) {
        begin(asking);
    }

    private void begin(ServerPlayer patient) {
        player = patient;
        spot = null;
        time = waited = 0;
    }

    private static boolean isSerious(ServerPlayer patient) {
        return patient.getHealth() < patient.getMaxHealth() * 0.5F;
    }

    /** From the first peaceful word on, whatever the trust. A scratch has to wait until nobody has been hurt for a moment. */
    private static boolean needsHelp(ServerPlayer patient) {
        PlayerRecord record = GuardianData.of(patient);
        return GuardianData.get(patient.server).mode() == WorldMode.PEACE && record.hasFlag(PlayerRecord.MET)
                && patient.getHealth() <= patient.getMaxHealth() - SCRATCH && !patient.getAbilities().invulnerable && patient.onGround()
                && !patient.isPassenger() && !DialogueService.isTalking(patient)
                && (isSerious(patient) || patient.tickCount - patient.getLastHurtByMobTimestamp() > CALM_SECONDS * 20
                || patient.getLastHurtByMob() == null) && record.isReady(COOLDOWN, patient.level().getGameTime());
    }

    @Override
    public boolean wantsToRun() {
        if (player == null && dragon.tickCount % 10 == 0) {
            dragon.brain().nearby(64.0).stream().filter(Heal::needsHelp).findFirst().ifPresent(this::begin);
        } else if (player != null && (!player.isAlive() || player.isRemoved() || player.level() != dragon.level()
                || player.distanceTo(dragon) > 80.0F || waited > APPROACH_LIMIT)) {
            player = null;
        }
        return player != null;
    }

    @Override
    public void tick() {
        ServerPlayer patient = player;
        if (patient == null) {
            return;
        }
        dragon.lookAtFor(patient, 5);
        if (spot == null || time == 0 && spot.distanceTo(patient.position()) > 10.0) {
            spot = Spots.beside(dragon, patient, Spots.from(patient, dragon), DISTANCE);
        }
        boolean standing = dragon.landAt(spot, 0.9);
        double distance = dragon.position().subtract(patient.position()).horizontalDistance();
        if (time == 0) {
            waited++;
            if (!standing || distance > 11.5) {
                return;
            }
            if (Math.abs(distance - DISTANCE) > 0.4 && waited < APPROACH_LIMIT / 2) {
                step(patient, distance);
                return;
            }
            action = isSerious(patient) ? DragonAction.HEAL : DragonAction.LICK;
            dragon.act(action, Licks.length(action));
            dragon.feel(Emotion.HAPPY, Licks.length(action));
            Voice.say(patient, action == DragonAction.HEAL ? "heal" : patient.getHealth() < patient.getMaxHealth() ? "lick_gentle" : "heal_none");
        } else if (distance > 12.5) {
            // The patient walked away: she follows and starts again.
            dragon.act(DragonAction.NONE, 0);
            time = 0;
            spot = null;
            return;
        }
        if (Licks.touches(action, time)) {
            lick(patient);
        }
        if (++time >= Licks.length(action)) {
            if (action == DragonAction.HEAL) {
                Voice.queue(patient, "heal_done");
            }
            player = null;
        }
    }

    /** The last small steps to the right distance. */
    private void step(ServerPlayer patient, double distance) {
        Vec3 away = Spots.from(patient, dragon).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        Vec3 next = dragon.position().add(away.scale(Math.max(-0.14, Math.min(0.14, DISTANCE - distance))));
        if (Math.abs(dragon.standingHeight(next.x, next.z) - dragon.getY()) < 2.5) {
            dragon.setPos(next);
        } else {
            waited = Math.max(waited, APPROACH_LIMIT / 2);
        }
    }

    private void lick(ServerPlayer patient) {
        boolean serious = action == DragonAction.HEAL;
        patient.heal(serious ? (float) (ServerConfig.HEAL_AMOUNT.get() / Licks.count(action)) : SCRATCH_HEALTH);
        PlayerRecord record = GuardianData.of(patient);
        record.startCooldown(COOLDOWN, patient.level().getGameTime(), ServerConfig.HEAL_COOLDOWN.get());
        GuardianData.changed(patient);
        double x = patient.getX();
        double y = patient.getY() + 0.4;
        double z = patient.getZ();
        patient.serverLevel().sendParticles(ParticleTypes.WITCH, x, y, z, 12, 0.35, 0.3, 0.35, 0.0);
        patient.serverLevel().sendParticles(ParticleTypes.END_ROD, x, y, z, 6, 0.3, 0.1, 0.3, 0.03);
        patient.serverLevel().sendParticles(ParticleTypes.HEART, x, y + 1.9, z, 1, 0.3, 0.1, 0.3, 0.0);
        patient.level().playSound(null, patient, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0F, 1.3F);
        patient.level().playSound(null, patient, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.NEUTRAL, 0.5F, 1.2F);
    }

    @Override
    public void stop() {
        if (dragon.action().isHealing()) {
            dragon.act(DragonAction.NONE, 0);
        }
        player = null;
    }
}
