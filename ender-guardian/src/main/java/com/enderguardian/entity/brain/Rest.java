package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import com.enderguardian.world.SafeSpots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

/** She thinks that a guardian needs a nap, carries them to the main island and covers them with her wing until they are fresh again. */
public final class Rest extends Carrier {
    public static final String COOLDOWN = "rest";
    /** Radius of the main island, on which she stays where she is. */
    private static final double HOME = 150.0;
    private static final int FETCH_LIMIT = 200;
    private static final int CARRY_TIME = 60;
    private static final int LOWER_LIMIT = 100;
    private static final int NAP = 440;
    private static final int FIRST_DEMAND = 600;

    private enum Phase { FETCH, CARRY, LOWER, NAP }

    private Phase phase = Phase.FETCH;
    private Vec3 bed = Vec3.ZERO;
    private boolean leaving;
    private boolean exhausted;
    /** In her front limbs instead of under her wing. */
    private boolean cuddles;

    Rest(GuardianDragon dragon) {
        super(dragon);
    }

    /** With or without consent to a nap; getting up again is always possible. */
    public void begin(ServerPlayer friend, String topic) {
        begin(friend, topic, false);
    }

    /** @param close in her front limbs instead of under her wing */
    public void begin(ServerPlayer friend, String topic, boolean close) {
        if (dragon.isVehicle() || player != null) {
            return;
        }
        player = friend;
        exhausted = false;
        cuddles = close;
        next(Phase.FETCH);
        Voice.say(friend, topic);
    }

    /** From her back into her front limbs, because she cannot fly any longer. */
    void carryHome(ServerPlayer friend) {
        player = friend;
        exhausted = true;
        cuddles = dragon.getRandom().nextBoolean();
        dragon.act(DragonAction.HOLD, CARRY_TIME + LOWER_LIMIT + 20);
        next(Phase.CARRY);
        Voice.say(friend, "ride_tired");
    }

    private void next(Phase next) {
        phase = next;
        time = 0;
        leaving = false;
    }

    @Override
    void onSneak() {
        if (phase == Phase.NAP && time > 20 || phase == Phase.CARRY && !exhausted) {
            leaving = true;
        }
    }

    /** From time to time she demands it by herself. */
    private void demand() {
        if (ServerConfig.REST_MINUTES.get() == 0 || dragon.isVehicle()) {
            return;
        }
        for (ServerPlayer candidate : dragon.brain().nearby(40.0)) {
            PlayerRecord record = GuardianData.of(candidate);
            if (!record.level().atLeast(TrustLevel.GUARDIAN) || GuardianData.get(candidate.server).mode() != WorldMode.PEACE) {
                continue;
            }
            long now = candidate.level().getGameTime();
            if (record.setFlag(PlayerRecord.RESTS)) {
                record.startCooldown(COOLDOWN, now, FIRST_DEMAND);
            }
            if (candidate.onGround() && !candidate.isPassenger() && record.isReady(COOLDOWN, now) && !Voice.isSpeakingTo(candidate)
                    && candidate.containerMenu == candidate.inventoryMenu
                    && !DialogueService.isTalking(candidate) && Protect.threats(candidate, 24.0).isEmpty()) {
                pause(candidate);
                DialogueService.demandRest(candidate, dragon);
                return;
            }
        }
    }

    private void pause(ServerPlayer friend) {
        int minutes = Math.max(1, ServerConfig.REST_MINUTES.get());
        GuardianData.of(friend).startCooldown(COOLDOWN, friend.level().getGameTime(), minutes * 60 * 3 / 4 + dragon.getRandom().nextInt(minutes * 30 + 1));
        GuardianData.changed(friend);
    }

    @Override
    public boolean wantsToRun() {
        if (player == null && dragon.tickCount % 40 == 0) {
            demand();
        } else if (player != null && (isLost(player) || phase != Phase.FETCH && player.getVehicle() != dragon)) {
            player.setForcedPose(null);
            player = null;
            dragon.act(DragonAction.NONE, 0);
        }
        return player != null;
    }

    @Override
    public void tick() {
        ServerPlayer friend = player;
        if (friend == null) {
            return;
        }
        time++;
        if (phase != Phase.NAP) {
            dragon.lookAtFor(friend, 5);
        }
        if (leaving) {
            Voice.say(friend, "rest_leave");
            finish();
            return;
        }
        switch (phase) {
            case FETCH -> fetch(friend);
            case CARRY -> carry(friend);
            case LOWER -> {
                dragon.landAt(bed, 0.4);
                if (dragon.isGrounded() || time > LOWER_LIMIT) {
                    dragon.act(cuddles ? DragonAction.CUDDLE : DragonAction.REST, NAP + 40);
                    friend.setForcedPose(Pose.SLEEPING);
                    dragon.feel(Emotion.HAPPY, 100);
                    Voice.queue(friend, cuddles ? "cuddle_down" : "rest_down");
                    next(Phase.NAP);
                }
            }
            default -> nap(friend);
        }
    }

    private void fetch(ServerPlayer friend) {
        if (time > FETCH_LIMIT) {
            player = null;
            return;
        }
        Vec3 place = Spots.beside(dragon, friend, Spots.from(friend, dragon), GuardianDragon.HOLD_FORWARD + 0.4);
        dragon.landAt(place, 0.8);
        if (friend.distanceTo(dragon) < (time > 30 ? 9.0F : 6.0F)) {
            dragon.act(DragonAction.HOLD, CARRY_TIME + LOWER_LIMIT + 20);
            if (lift(friend)) {
                next(Phase.CARRY);
            } else {
                finish();
            }
        }
    }

    /** Up into the air with a few beats of her wings; from far away she takes the short way through the void. */
    private void carry(ServerPlayer friend) {
        if (time == 8) {
            friend.displayClientMessage(Component.translatable(exhausted ? "message.enderguardian.home" : "message.enderguardian.rest"), true);
        }
        dragon.flyTo(dragon.position().add(0.0, 3.0, 0.0), 0.12, 0.1, false);
        if (time < CARRY_TIME || exhausted && time < 240 && Voice.isSpeakingTo(friend)) {
            return;
        }
        boolean home = dragon.position().horizontalDistance() < HOME;
        Vec3 below = home ? SafeSpots.ground(friend.serverLevel(), dragon.position()) : null;
        if (below != null && SafeSpots.isSafe(friend.serverLevel(), BlockPos.containing(below)) && dragon.getY() - below.y < 30.0) {
            bed = below;
        } else {
            bed = SafeSpots.home(friend.serverLevel());
            portal(friend);
            friend.serverLevel().getChunk(BlockPos.containing(bed));
            dragon.blinkTo(bed.add(0.0, 5.0, 0.0));
            friend.serverLevel().getChunkSource().move(friend);
            portal(friend);
        }
        dragon.act(DragonAction.HOLD, LOWER_LIMIT + 20);
        next(Phase.LOWER);
    }

    private void portal(ServerPlayer friend) {
        friend.level().playSound(null, dragon.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.5F, 0.6F);
        friend.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, friend.getX(), friend.getY() + 1.0, friend.getZ(), 80, 1.4, 1.6, 1.4, 0.06);
    }

    private void nap(ServerPlayer friend) {
        dragon.landAt(dragon.position(), 0.4);
        if (time == 30) {
            friend.displayClientMessage(Component.translatable("message.enderguardian.get_up"), true);
        }
        if (time % 20 == 0) {
            friend.heal(1.0F);
        }
        if (time % 90 == 0) {
            dragon.playSound(SoundEvents.ENDER_DRAGON_AMBIENT, 0.25F, 0.5F);
        }
        if (time == NAP / 2) {
            Voice.remark(friend, "sleep_talk", 5);
        }
        if (time < NAP) {
            return;
        }
        friend.setHealth(friend.getMaxHealth());
        friend.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        GuardianData.of(friend).refresh();
        pause(friend);
        finish();
        Voice.say(friend, "rest_wake");
    }

    @Override
    void finish() {
        if (player != null) {
            dragon.act(DragonAction.NONE, 0);
            player.setForcedPose(null);
        }
        super.finish();
    }
}
