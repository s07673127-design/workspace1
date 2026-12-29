package com.enderguardian.minigame;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.trust.Trust;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import com.enderguardian.voice.VoiceLines;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Board games between players and her. The server knows the rules, clients only send the number of a move. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class MiniGames {
    public static final int LEAVE = -1;
    public static final int AGAIN = -2;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double MAX_DISTANCE = 26.0;

    private static final class Match {
        private final GuardianDragon dragon;
        private final GameKind kind;
        private Board board;
        /** Side of the player. */
        private int side;
        private int last = -1;
        private int wins;
        private int losses;
        private int pause;
        private int moves;
        private String line = "";
        @Nullable
        private CompletableFuture<Integer> thought;

        private Match(GuardianDragon dragon, GameKind kind) {
            this.dragon = dragon;
            this.kind = kind;
            board = kind.start();
        }

        private boolean isHerTurn() {
            return !board.isOver() && board.side() != side;
        }
    }

    private static final Map<UUID, Match> MATCHES = new HashMap<>();

    private MiniGames() {
    }

    public static boolean isPlaying(ServerPlayer player) {
        return MATCHES.containsKey(player.getUUID());
    }

    /** Moves of both sides in the current game. */
    public static int movesOf(ServerPlayer player) {
        Match match = MATCHES.get(player.getUUID());
        return match == null ? 0 : match.moves;
    }

    @Nullable
    public static ServerPlayer partnerOf(GuardianDragon dragon) {
        for (Map.Entry<UUID, Match> entry : MATCHES.entrySet()) {
            if (entry.getValue().dragon == dragon && dragon.level().getPlayerByUUID(entry.getKey()) instanceof ServerPlayer player) {
                return player;
            }
        }
        return null;
    }

    public static void start(ServerPlayer player, GuardianDragon dragon, GameKind kind) {
        Match match = new Match(dragon, kind);
        MATCHES.put(player.getUUID(), match);
        speak(player, match, "game_" + kind.id());
        show(player, match);
    }

    private static void speak(ServerPlayer player, Match match, String topic) {
        VoiceLines.Line line = Voice.say(player, topic);
        if (line != null) {
            match.line = line.id();
        }
    }

    private static void show(ServerPlayer player, Match match) {
        Board board = match.board;
        boolean yours = !board.isOver() && !match.isHerTurn();
        GameView.Status status = board.isOver() ? board.winner() == Board.NOBODY ? GameView.Status.DRAW : board.winner() == match.side ? GameView.Status.WON
                : GameView.Status.LOST : !yours ? GameView.Status.THINKING : board.isCheck() ? GameView.Status.CHECK : GameView.Status.YOUR_TURN;
        GuardianNetwork.sendGame(player, new GameView(match.dragon.getId(), Voice.speaker(GuardianData.of(player)), match.kind, match.side, board.cells(),
                yours ? board.moves() : List.of(), match.last, status, match.line, match.wins, match.losses));
    }

    /** A move or a button of a client. */
    public static void answer(ServerPlayer player, int answer) {
        Match match = MATCHES.get(player.getUUID());
        if (match == null) {
            return;
        }
        if (answer == LEAVE) {
            end(player);
        } else if (answer == AGAIN && match.board.isOver()) {
            match.board = match.kind.start();
            match.last = -1;
            match.moves = 0;
            // The other one begins now.
            match.side = 1 - match.side;
            speak(player, match, "game_" + match.kind.id());
            show(player, match);
        } else if (!match.isHerTurn() && match.board.moves().contains(answer)) {
            move(player, match, answer);
        }
    }

    private static void move(ServerPlayer player, Match match, int move) {
        boolean hers = match.isHerTurn();
        match.board.play(move);
        match.last = move;
        match.moves++;
        if (match.board.isOver()) {
            finish(player, match);
        } else if (!Voice.isSpeakingTo(player)) {
            if (hers && match.board.isCheck()) {
                speak(player, match, "game_check");
            } else if (hers && match.board.tookPiece() && player.getRandom().nextInt(3) == 0) {
                speak(player, match, "game_take");
            } else if (!hers && player.getRandom().nextInt(5) == 0) {
                speak(player, match, "game_think");
            }
        }
        show(player, match);
    }

    private static void finish(ServerPlayer player, Match match) {
        int winner = match.board.winner();
        PlayerRecord record = GuardianData.of(player);
        if (winner == match.side) {
            match.wins++;
            match.dragon.feelings().set(Emotion.ANNOYED, 900);
            speak(player, match, "game_lose");
            if (record.tryCooldown("game." + match.kind.id(), player.level().getGameTime(), 300)) {
                Trust.change(player, match.kind == GameKind.CHESS ? 3 : 1);
            }
        } else if (winner == Board.NOBODY) {
            match.dragon.feelings().set(Emotion.CURIOUS, 1200);
            speak(player, match, "game_draw");
        } else {
            match.losses++;
            match.dragon.feelings().set(Emotion.EXCITED, 1800);
            speak(player, match, "game_win");
        }
    }

    public static void end(ServerPlayer player) {
        if (MATCHES.remove(player.getUUID()) != null) {
            GuardianNetwork.sendGame(player, GameView.closed());
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || MATCHES.isEmpty()) {
            return;
        }
        for (UUID id : List.copyOf(MATCHES.keySet())) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(id);
            if (player == null) {
                MATCHES.remove(id);
            } else {
                tick(player, MATCHES.get(id));
            }
        }
    }

    private static void tick(ServerPlayer player, Match match) {
        GuardianDragon dragon = match.dragon;
        if (dragon.isRemoved() || !player.isAlive() || dragon.level() != player.level() || dragon.distanceTo(player) > MAX_DISTANCE
                || !GuardianData.get(player.server).mode().isCalm() || dragon.brain().rescue().isSaving(player)) {
            end(player);
        } else if (match.isHerTurn()) {
            think(player, match);
        }
    }

    /** She needs a moment for every move; the search itself runs beside the server thread. */
    private static void think(ServerPlayer player, Match match) {
        if (match.thought == null) {
            Board board = match.board.copy();
            long seed = player.getRandom().nextLong();
            match.pause = 18 + player.getRandom().nextInt(20);
            match.thought = CompletableFuture.supplyAsync(() -> board.think(new Random(seed)), Util.backgroundExecutor());
        }
        if (--match.pause > 0 || !match.thought.isDone()) {
            return;
        }
        int move;
        try {
            move = match.thought.join();
        } catch (RuntimeException broken) {
            LOGGER.error("She could not decide on a move", broken);
            move = match.board.moves().get(0);
        }
        match.thought = null;
        move(player, match, move);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        MATCHES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        MATCHES.clear();
    }
}
