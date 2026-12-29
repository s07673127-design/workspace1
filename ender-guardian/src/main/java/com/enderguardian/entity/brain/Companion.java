package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What she does when nothing happens: circles, sits, walks along. The more she trusts, the closer she stays. */
final class Companion implements Behaviour {
    /** Usual distance for every trust level. */
    private static final double[] DISTANCE = {30.0, 23.0, 17.0, 13.0, 10.0};
    private static final double WALK_SPEED = 0.17;

    private enum Mood { CIRCLE, SIT, WALK, SLEEP }

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer friend;
    @Nullable
    private Vec3 spot;
    private Mood mood = Mood.CIRCLE;
    private int time;
    private int called;
    /** Ticks she has been standing in one place. */
    private int standing;
    private boolean wantsToSit;
    private double angle;
    private boolean mumbled;

    Companion(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    /** She lies down where she is, or beside the player who asked for it. */
    void sleep(ServerPlayer player) {
        friend = player;
        called = 0;
        choose(Mood.SLEEP, 1200 + dragon.getRandom().nextInt(1200));
        mumbled = false;
        Voice.say(player, "sleep_start");
    }

    boolean isSleeping() {
        return mood == Mood.SLEEP;
    }

    private void wake(@Nullable ServerPlayer player) {
        if (dragon.action() == DragonAction.SLEEP) {
            dragon.act(DragonAction.NONE, 0);
            if (player != null) {
                dragon.feelings().set(Emotion.HAPPY, 2400);
                Voice.remark(player, "wake", 5);
            }
        }
    }

    void comeTo(ServerPlayer player) {
        wake(null);
        friend = player;
        called = 300;
        choose(Mood.SIT, 300);
    }

    @Override
    public boolean wantsToRun() {
        if (called > 0) {
            called--;
        }
        if (friend != null && (!friend.isAlive() || friend.isRemoved() || friend.isSpectator() || friend.level() != dragon.level())) {
            friend = null;
            called = 0;
        }
        if (called == 0 && mood != Mood.SLEEP && dragon.tickCount % 40 == 0 || friend == null) {
            ServerPlayer best = favourite();
            if (best != friend) {
                friend = best;
                spot = null;
            }
        }
        return friend != null;
    }

    /** Whoever asked for her company comes first, then trust counts more than distance. */
    @Nullable
    private ServerPlayer favourite() {
        ServerPlayer best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (ServerPlayer player : dragon.brain().nearby(512.0)) {
            PlayerRecord record = GuardianData.of(player);
            double score = record.trust() + (record.hasFlag(PlayerRecord.ESCORT) ? 200.0 : 0.0) - player.distanceTo(dragon) * 0.5;
            if (score > bestScore) {
                best = player;
                bestScore = score;
            }
        }
        return best;
    }

    private void choose(Mood next, int ticks) {
        mood = next;
        time = ticks;
        spot = null;
        standing = 0;
        wantsToSit = dragon.getRandom().nextInt(3) > 0;
        if (dragon.action() == DragonAction.SIT) {
            dragon.act(DragonAction.NONE, 0);
        }
    }

    @Override
    public void start() {
        if (mood != Mood.SLEEP) {
            choose(Mood.SIT, 200);
        }
    }

    /** Something more important woke her. */
    @Override
    public void stop() {
        wake(null);
        if (dragon.action() == DragonAction.SIT && !DialogueService.isTalking(dragon)) {
            dragon.act(DragonAction.NONE, 0);
        }
        mood = Mood.SIT;
    }

    @Override
    public void tick() {
        ServerPlayer player = friend;
        if (player == null) {
            return;
        }
        PlayerRecord record = GuardianData.of(player);
        TrustLevel level = record.level();
        if (mood == Mood.SLEEP) {
            rest(player);
            return;
        }
        boolean stay = record.hasFlag(PlayerRecord.STAY) && called == 0;
        boolean escort = !stay && record.hasFlag(PlayerRecord.ESCORT);
        double keep = called > 0 ? 8.5 : DISTANCE[level.ordinal()];
        dragon.lookAt(player);
        double away = dragon.position().subtract(player.position()).horizontalDistance();
        if (stay) {
            if (spot == null) {
                spot = dragon.isGrounded() ? dragon.position() : Spots.beside(dragon, player, Spots.from(player, dragon), 10.0);
            }
            dragon.landAt(spot, 0.8);
            if (record.hasFlag(PlayerRecord.SEATED) && dragon.isGrounded() && dragon.action() == DragonAction.NONE) {
                dragon.act(DragonAction.SIT, 100000);
            }
            settle(player, true);
        } else if (--time <= 0 && !escort && level.atLeast(TrustLevel.ACQUAINTANCE) && called == 0 && dragon.isGrounded()
                && dragon.getRandom().nextInt(dragon.mood() == Emotion.TIRED ? 2 : 5) == 0 && Protect.threats(player, 24.0).isEmpty()) {
            sleep(player);
            return;
        } else if (time <= 0) {
            choose(escort || dragon.getRandom().nextInt(3) == 0 ? Mood.CIRCLE : Mood.SIT, 260 + dragon.getRandom().nextInt(320));
        }
        if (!stay && mood == Mood.CIRCLE) {
            circle(player, escort ? 9.0 : keep + 3.0, escort ? 8.0 : 13.0);
        } else if (!stay) {
            sit(player, keep, away, level);
        }
        if (dragon.tickCount % 20 == 0) {
            talk(player, record, level);
        }
    }

    /** Finds a place, lies down, breathes slowly and sometimes talks in her dreams. */
    private void rest(ServerPlayer player) {
        double away = dragon.position().subtract(player.position()).horizontalDistance();
        if (spot == null) {
            spot = dragon.isGrounded() && away < 40.0 ? dragon.position() : Spots.beside(dragon, player, Spots.from(player, dragon), 10.0);
        }
        if (!dragon.landAt(spot, 0.8) || !dragon.isGrounded()) {
            return;
        }
        if (--time <= 0 || away > 60.0) {
            wake(player);
            choose(Mood.SIT, 300);
            return;
        }
        if (dragon.action() != DragonAction.SLEEP && !Voice.isSpeakingTo(player)) {
            dragon.act(DragonAction.SLEEP, time + 20);
        }
        if (dragon.action() == DragonAction.SLEEP) {
            dragon.lookAt(null);
            if (dragon.tickCount % 90 == 0) {
                dragon.playSound(SoundEvents.ENDER_DRAGON_AMBIENT, 0.25F, 0.5F);
            }
            if (!mumbled && time < 700 && away < 24.0) {
                mumbled = true;
                Voice.remark(player, "sleep_talk", 60);
            }
        }
    }

    private void circle(ServerPlayer player, double radius, double height) {
        angle += 0.55 / radius;
        Vec3 place = player.position().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
        dragon.flyTo(place, place.distanceTo(dragon.position()) > 24.0 ? 1.6 : 0.8, 0.1, true);
    }

    private void sit(ServerPlayer player, double keep, double away, TrustLevel level) {
        if (level.atLeast(TrustLevel.TRUSTED) && away > keep + 4.0 && away < keep + 16.0 && dragon.walkTo(player.position(), WALK_SPEED)) {
            mood = Mood.WALK;
            spot = null;
            return;
        }
        mood = Mood.SIT;
        if (spot == null || spot.subtract(player.position()).horizontalDistance() > keep + 14.0) {
            spot = dragon.isGrounded() && away < keep + 6.0 && away > 5.0 ? dragon.position()
                    : Spots.beside(dragon, player, Spots.from(player, dragon).yRot((dragon.getRandom().nextFloat() - 0.5F)), keep);
        }
        if (dragon.landAt(spot, away > 30.0 ? 1.6 : 0.8) && !dragon.isGrounded()) {
            choose(Mood.CIRCLE, 200);
        }
        settle(player, wantsToSit);
    }

    /** After a moment in one place she sits down like a cat, sometimes with a remark. */
    private void settle(ServerPlayer player, boolean sits) {
        standing = dragon.isGrounded() ? standing + 1 : 0;
        if (sits && standing > 50 && dragon.action() == DragonAction.NONE) {
            dragon.act(DragonAction.SIT, 100000);
            if (player.distanceTo(dragon) < 24.0F && dragon.getRandom().nextInt(3) == 0) {
                Voice.remark(player, "sit_down", 300);
            }
        }
    }

    private void talk(ServerPlayer player, PlayerRecord record, TrustLevel level) {
        int pause = ServerConfig.IDLE_TALK.get();
        if (pause == 0 || player.distanceTo(dragon) > 36.0F || Voice.isSpeakingTo(player)
                || DialogueService.isTalking(player) || !record.isReady("idle", player.level().getGameTime())) {
            return;
        }
        record.startCooldown("idle", player.level().getGameTime(), pause / 2 + dragon.getRandom().nextInt(pause));
        String mood = dragon.feelings().topic();
        Voice.remark(player, !mood.isEmpty() && dragon.getRandom().nextInt(2) == 0 ? mood : "idle_" + level.ordinal(), 30);
    }
}
