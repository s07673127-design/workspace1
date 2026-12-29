package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.Licks;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/** She holds a friend in her front limbs: a lick, a joke, rock, paper, scissors, a doll game, a hug, or a scolding. */
public final class Play extends Carrier {
    public static final String COOLDOWN = "play";
    private static final int FETCH_LIMIT = 200;
    private static final int LIFT_TIME = 30;
    private static final int HOLD_LIMIT = 6000;
    private static final int FIRST_TIME = 180;
    private static final int DOLL_TIME = 111;

    private enum Phase { FETCH, LIFT, LICK, JOKE, GAME, DOLL, HUG, SCOLD, DOWN }

    public enum Kind {
        GAMES("play_done"), DOLL("play_done"), HUG("hug_done"), SCOLD("scold_done");

        private final String farewell;

        Kind(String farewell) {
            this.farewell = farewell;
        }
    }

    /** What she does with her doll, every time in another order. */
    private enum Toy {
        SWING(DragonAction.DOLL_SWING, "doll_swing"), TOSS(DragonAction.DOLL_TOSS, "doll_toss"), LOOK(DragonAction.PLAY, "doll_look"),
        LICK(DragonAction.PLAY_LICK, "");

        private final DragonAction action;
        private final String topic;

        Toy(DragonAction action, String topic) {
            this.action = action;
            this.topic = topic;
        }
    }

    public enum Hand {
        ROCK, PAPER, SCISSORS;

        /** 1 if this hand wins, 0 for a draw, -1 if the other one wins. */
        public int against(Hand other) {
            int difference = Math.floorMod(ordinal() - other.ordinal(), 3);
            return difference == 2 ? -1 : difference;
        }

        public Component title() {
            return Component.translatable("gui.enderguardian.hand." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private Phase phase = Phase.FETCH;
    private Vec3 origin = Vec3.ZERO;
    private int games;
    private boolean leaving;
    private Kind kind = Kind.GAMES;
    private final Deque<Toy> toys = new ArrayDeque<>();

    Play(GuardianDragon dragon) {
        super(dragon);
    }

    public void begin(ServerPlayer friend, String topic) {
        begin(friend, Kind.GAMES, topic);
    }

    public void begin(ServerPlayer friend, Kind chosen, String topic) {
        if (dragon.isVehicle() || player != null) {
            return;
        }
        player = friend;
        leaving = false;
        kind = chosen;
        toys.clear();
        games = 1 + dragon.getRandom().nextInt(2);
        next(Phase.FETCH);
        pause(friend);
        if (!topic.isEmpty()) {
            Voice.say(friend, topic);
        }
    }

    private void pause(ServerPlayer friend) {
        int seconds = Math.max(30, ServerConfig.PLAY_PAUSE.get());
        GuardianData.of(friend).startCooldown(COOLDOWN, friend.level().getGameTime(), seconds * 3 / 4 + dragon.getRandom().nextInt(seconds / 2 + 1));
        GuardianData.changed(friend);
    }

    private void next(Phase next) {
        phase = next;
        time = 0;
    }

    @Override
    void onSneak() {
        leaving = true;
    }

    private void lookForFun() {
        if (ServerConfig.PLAY_PAUSE.get() == 0 || dragon.isVehicle() || dragon.brain().isSleeping() || dragon.feelings().isGrumpy()) {
            return;
        }
        for (ServerPlayer candidate : dragon.brain().nearby(32.0)) {
            PlayerRecord record = GuardianData.of(candidate);
            if (!record.level().atLeast(TrustLevel.TRUSTED) || GuardianData.get(candidate.server).mode() != WorldMode.PEACE) {
                continue;
            }
            long now = candidate.level().getGameTime();
            if (record.setFlag(PlayerRecord.PLAYS)) {
                record.startCooldown(COOLDOWN, now, FIRST_TIME);
            }
            if (candidate.onGround() && !candidate.isPassenger() && record.isReady(COOLDOWN, now) && !record.hasFlag(PlayerRecord.STAY)
                    && candidate.containerMenu == candidate.inventoryMenu && !Voice.isSpeakingTo(candidate) && !DialogueService.isTalking(candidate)
                    && Protect.threats(candidate, 24.0).isEmpty()) {
                boolean cheerful = dragon.feelings().isCheerful();
                int choice = dragon.getRandom().nextInt(4);
                if (cheerful && choice < 2) {
                    begin(candidate, Kind.HUG, "hug_want");
                } else if (choice == 3) {
                    begin(candidate, Kind.DOLL, "doll_want");
                } else {
                    begin(candidate, "bored");
                }
                return;
            }
        }
    }

    @Override
    public boolean wantsToRun() {
        if (player == null && dragon.tickCount % 40 == 20) {
            lookForFun();
        } else if (player != null && (isLost(player) || phase != Phase.FETCH && player.getVehicle() != dragon)) {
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
        dragon.lookAtFor(friend, 5);
        if (phase != Phase.FETCH) {
            dragon.landAt(dragon.position(), 0.4);
            if (leaving && phase != Phase.DOWN) {
                DialogueService.close(friend);
                down(friend);
            }
        }
        switch (phase) {
            case FETCH -> fetch(friend);
            case LIFT -> {
                if (time == 8) {
                    friend.displayClientMessage(Component.translatable("message.enderguardian.get_down"), true);
                }
                if (time > LIFT_TIME && !Voice.isSpeakingTo(friend)) {
                    held(friend);
                }
            }
            case LICK -> {
                if (Licks.touches(DragonAction.PLAY_LICK, time)) {
                    friend.serverLevel().sendParticles(ParticleTypes.HEART, friend.getX(), friend.getY() + 2.2, friend.getZ(), 2, 0.3, 0.1, 0.3, 0.0);
                    friend.heal(2.0F);
                    Voice.say(friend, "play_lick");
                }
                if (time >= Licks.length(DragonAction.PLAY_LICK) && !Voice.isSpeakingTo(friend)) {
                    dragon.act(DragonAction.PLAY, HOLD_LIMIT);
                    if (kind == Kind.DOLL) {
                        doll(friend);
                    } else {
                        again(friend);
                    }
                }
            }
            case JOKE -> {
                if (time > 30 && !Voice.isSpeakingTo(friend)) {
                    again(friend);
                }
            }
            case DOLL -> {
                if (time > DOLL_TIME && !Voice.isSpeakingTo(friend)) {
                    doll(friend);
                }
            }
            case HUG -> {
                if (time % 25 == 10) {
                    friend.serverLevel().sendParticles(ParticleTypes.HEART, friend.getX(), friend.getY() + 2.2, friend.getZ(), 1, 0.5, 0.2, 0.5, 0.0);
                }
                if (time == 40) {
                    Voice.say(friend, "hug_hold");
                    friend.heal(4.0F);
                }
                if (time > 120 && !Voice.isSpeakingTo(friend)) {
                    down(friend);
                }
            }
            case SCOLD -> {
                if (time > 45 && !Voice.isSpeakingTo(friend)) {
                    if (games-- > 0) {
                        Voice.say(friend, "scold");
                        next(Phase.SCOLD);
                    } else {
                        down(friend);
                    }
                }
            }
            case GAME -> {
                if (!DialogueService.isTalking(friend) && !Voice.isSpeakingTo(friend) || time > HOLD_LIMIT - 200) {
                    down(friend);
                }
            }
            default -> {
                if (time > 25) {
                    finish();
                }
            }
        }
    }

    private void fetch(ServerPlayer friend) {
        if (time > FETCH_LIMIT || leaving) {
            player = null;
            dragon.act(DragonAction.NONE, 0);
            return;
        }
        Vec3 place = Spots.beside(dragon, friend, Spots.from(friend, dragon), 5.0);
        dragon.landAt(place, 0.8);
        if (dragon.isGrounded() && friend.distanceTo(dragon) < 8.0F && time > 20) {
            origin = friend.position();
            dragon.act(kind == Kind.SCOLD ? DragonAction.SCOLD : DragonAction.PLAY, HOLD_LIMIT);
            dragon.feel(kind == Kind.SCOLD ? Emotion.ANGRY : Emotion.HAPPY, 200);
            if (lift(friend)) {
                next(Phase.LIFT);
            } else {
                finish();
            }
        }
    }

    /** The player is up there, now it begins. */
    private void held(ServerPlayer friend) {
        switch (kind) {
            case DOLL -> {
                List<Toy> order = new ArrayList<>(List.of(Toy.values()));
                Collections.shuffle(order, new Random(dragon.getRandom().nextLong()));
                toys.addAll(order);
                doll(friend);
            }
            case HUG -> {
                dragon.act(DragonAction.HUG, HOLD_LIMIT);
                next(Phase.HUG);
            }
            case SCOLD -> {
                games = 1;
                dragon.playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.0F, 0.9F);
                Voice.say(friend, "scold");
                next(Phase.SCOLD);
            }
            default -> choose(friend);
        }
    }

    private void doll(ServerPlayer friend) {
        Toy toy = toys.poll();
        if (toy == null) {
            down(friend);
        } else if (toy == Toy.LICK) {
            dragon.act(toy.action, Licks.length(toy.action) + 100);
            next(Phase.LICK);
        } else {
            dragon.act(toy.action, HOLD_LIMIT);
            Voice.say(friend, toy.topic);
            next(Phase.DOLL);
        }
    }

    private void choose(ServerPlayer friend) {
        games--;
        switch (dragon.getRandom().nextInt(3)) {
            case 0 -> {
                dragon.act(DragonAction.PLAY_LICK, Licks.length(DragonAction.PLAY_LICK) + 100);
                next(Phase.LICK);
            }
            case 1 -> {
                Voice.say(friend, "joke");
                next(Phase.JOKE);
            }
            default -> {
                DialogueService.playHands(friend, dragon, "rps_start", null);
                next(Phase.GAME);
            }
        }
    }

    private void again(ServerPlayer friend) {
        if (games > 0) {
            choose(friend);
        } else {
            down(friend);
        }
    }

    private void down(ServerPlayer friend) {
        dragon.act(DragonAction.REACH, 40);
        Voice.say(friend, kind.farewell);
        if (kind == Kind.SCOLD) {
            dragon.feelings().set(Emotion.ANNOYED, 2400);
        } else {
            dragon.feelings().played();
        }
        next(Phase.DOWN);
    }

    @Override
    void finish() {
        ServerPlayer friend = player;
        if (friend != null) {
            dragon.act(DragonAction.NONE, 0);
            release(friend, origin);
        }
        player = null;
    }
}
