package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Voice;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What she does when nothing happens: circles, sits, walks along. The more she trusts, the closer she stays. */
final class Companion implements Behaviour {
    /** Usual distance for every trust level. */
    private static final double[] DISTANCE = {30.0, 23.0, 17.0, 13.0, 10.0};
    private static final double WALK_SPEED = 0.17;

    private enum Mood { CIRCLE, SIT, WALK }

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer friend;
    @Nullable
    private Vec3 spot;
    private Mood mood = Mood.CIRCLE;
    private int time;
    private int called;
    private double angle;

    Companion(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    void comeTo(ServerPlayer player) {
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
        if (called == 0 && dragon.tickCount % 40 == 0 || friend == null) {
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
    }

    @Override
    public void start() {
        choose(Mood.SIT, 200);
    }

    @Override
    public void tick() {
        ServerPlayer player = friend;
        if (player == null) {
            return;
        }
        PlayerRecord record = GuardianData.of(player);
        TrustLevel level = record.level();
        boolean escort = record.hasFlag(PlayerRecord.ESCORT);
        double keep = called > 0 ? 8.5 : DISTANCE[level.ordinal()];
        dragon.lookAt(player);
        double away = dragon.position().subtract(player.position()).horizontalDistance();
        if (--time <= 0) {
            choose(escort || dragon.getRandom().nextInt(3) == 0 ? Mood.CIRCLE : Mood.SIT, 260 + dragon.getRandom().nextInt(320));
        }
        if (mood == Mood.CIRCLE) {
            circle(player, escort ? 9.0 : keep + 3.0, escort ? 8.0 : 13.0);
        } else {
            sit(player, keep, away, level);
        }
        if (dragon.tickCount % 20 == 0) {
            talk(player, record, level);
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
    }

    private void talk(ServerPlayer player, PlayerRecord record, TrustLevel level) {
        int pause = ServerConfig.IDLE_TALK.get();
        if (pause == 0 || !level.atLeast(TrustLevel.ACQUAINTANCE) || player.distanceTo(dragon) > 36.0F || Voice.isSpeakingTo(player)
                || DialogueService.isTalking(player) || !record.isReady("idle", player.level().getGameTime())) {
            return;
        }
        record.startCooldown("idle", player.level().getGameTime(), pause / 2 + dragon.getRandom().nextInt(pause));
        Voice.remark(player, "idle_" + level.ordinal(), 30);
    }
}
