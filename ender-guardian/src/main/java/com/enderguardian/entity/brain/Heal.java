package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Comes to a wounded friend, lowers her head and licks the wounds, which heals them. */
final class Heal implements Behaviour {
    static final String COOLDOWN = "heal";
    private static final float LOW_HEALTH = 0.4F;
    private static final int APPROACH_LIMIT = 300;
    /** Looking, then three licks, then a last look. */
    private static final int FIRST_LICK = 34;
    private static final int LICK_INTERVAL = 22;
    private static final int LICKS = 3;
    private static final int LENGTH = FIRST_LICK + LICK_INTERVAL * LICKS + 14;

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer player;
    @Nullable
    private Vec3 spot;
    private int time;
    private int waited;

    Heal(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    void request(ServerPlayer asking) {
        begin(asking);
    }

    private void begin(ServerPlayer patient) {
        player = patient;
        spot = null;
        time = waited = 0;
    }

    private static boolean needsHelp(ServerPlayer patient) {
        PlayerRecord record = GuardianData.of(patient);
        return record.level().atLeast(TrustLevel.GUARDIAN) && patient.getHealth() <= patient.getMaxHealth() * LOW_HEALTH
                && !patient.getAbilities().invulnerable && patient.onGround() && !patient.isPassenger()
                && record.isReady(COOLDOWN, patient.level().getGameTime());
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
            spot = Spots.beside(dragon, patient, Spots.from(patient, dragon), 7.2);
        }
        boolean standing = dragon.landAt(spot, 0.9);
        double distance = dragon.position().subtract(patient.position()).horizontalDistance();
        if (time == 0) {
            waited++;
            if (!standing || distance > 9.5) {
                return;
            }
            dragon.act(DragonAction.HEAL, LENGTH);
            dragon.feel(Emotion.HAPPY, LENGTH);
            Voice.say(patient, "heal");
        } else if (distance > 11.0) {
            // The patient walked away: she follows and starts again.
            dragon.act(DragonAction.NONE, 0);
            time = 0;
            spot = null;
            return;
        }
        time++;
        int lick = time - FIRST_LICK;
        if (lick >= 0 && lick % LICK_INTERVAL == 0 && lick / LICK_INTERVAL < LICKS) {
            lick(patient);
        }
        if (time >= LENGTH) {
            player = null;
        }
    }

    private void lick(ServerPlayer patient) {
        patient.heal((float) (ServerConfig.HEAL_AMOUNT.get() / LICKS));
        PlayerRecord record = GuardianData.of(patient);
        record.startCooldown(COOLDOWN, patient.level().getGameTime(), ServerConfig.HEAL_COOLDOWN.get());
        GuardianData.changed(patient);
        double x = patient.getX();
        double y = patient.getY() + 1.1;
        double z = patient.getZ();
        patient.serverLevel().sendParticles(ParticleTypes.WITCH, x, y, z, 14, 0.35, 0.5, 0.35, 0.0);
        patient.serverLevel().sendParticles(ParticleTypes.END_ROD, x, y, z, 8, 0.3, 0.5, 0.3, 0.03);
        patient.serverLevel().sendParticles(ParticleTypes.HEART, x, y + 0.9, z, 1, 0.3, 0.1, 0.3, 0.0);
        patient.level().playSound(null, patient, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0F, 1.3F);
        patient.level().playSound(null, patient, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.NEUTRAL, 0.5F, 1.2F);
    }

    @Override
    public void stop() {
        if (dragon.action() == DragonAction.HEAL) {
            dragon.act(DragonAction.NONE, 0);
        }
        player = null;
    }
}
