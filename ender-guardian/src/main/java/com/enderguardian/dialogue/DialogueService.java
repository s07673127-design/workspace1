package com.enderguardian.dialogue;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.brain.Play;
import com.enderguardian.minigame.GameKind;
import com.enderguardian.minigame.MiniGames;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.quest.Quest;
import com.enderguardian.quest.QuestService;
import com.enderguardian.registry.ModRegistry;
import com.enderguardian.trust.Trust;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Voice;
import com.enderguardian.voice.VoiceLines;
import com.enderguardian.world.DragonManager;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Runs the conversations. The server decides what can be answered; clients only send the number of an answer. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class DialogueService {
    /** Node name that shows the quest board instead of a node of a file. */
    private static final String QUESTS = "quests";
    private static final String MENU = "menu";
    private static final double MAX_DISTANCE = 26.0;
    private static final int LEAVE = -1;
    private static final Logger LOGGER = LogUtils.getLogger();

    private record Choice(Component label, DialogueView.Style style, Runnable action) {
    }

    private static final class Session {
        private final GuardianDragon dragon;
        private List<Choice> choices = List.of();
        private String line = "";
        /** What closing the window means, if it is an answer. */
        @Nullable
        private Runnable onLeave;

        private Session(GuardianDragon dragon) {
            this.dragon = dragon;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private DialogueService() {
    }

    public static boolean isTalking(ServerPlayer player) {
        return SESSIONS.containsKey(player.getUUID()) || MiniGames.isPlaying(player);
    }

    public static boolean isTalking(GuardianDragon dragon) {
        return partnerOf(dragon) != null;
    }

    /** One of the players who talk to her. */
    @Nullable
    public static ServerPlayer partnerOf(GuardianDragon dragon) {
        for (Map.Entry<UUID, Session> entry : SESSIONS.entrySet()) {
            if (entry.getValue().dragon == dragon && dragon.level().getPlayerByUUID(entry.getKey()) instanceof ServerPlayer player) {
                return player;
            }
        }
        return MiniGames.partnerOf(dragon);
    }

    // ---- start and end ---------------------------------------------------------------------------------------------

    public static void open(ServerPlayer player, GuardianDragon dragon) {
        if (!GuardianData.get(player.server).mode().isCalm() || !player.isAlive() || dragon.brain().rescue().isSaving(player) || player.getVehicle() == dragon
                || MiniGames.isPlaying(player)) {
            return;
        }
        SESSIONS.put(player.getUUID(), new Session(dragon));
        PlayerRecord record = GuardianData.of(player);
        if (!record.hasFlag(PlayerRecord.MET)) {
            boolean asked = !record.setFlag(PlayerRecord.ASKED);
            show(player, record.hasFlag(PlayerRecord.FOUGHT) ? "first_return" : asked ? "first_again" : "first_meeting");
        } else {
            speak(player, dragon.brain().isSleeping() ? "wake" : greeting(player, record, dragon));
            show(player, MENU);
        }
    }

    /** What she says first depends on what she remembers and what she sees. */
    static String greeting(ServerPlayer player, PlayerRecord record, GuardianDragon dragon) {
        long now = player.level().getGameTime();
        TrustLevel level = record.level();
        if (QuestService.hasFinished(player)) {
            return "quest_ready";
        }
        if (record.clearFlag(PlayerRecord.DIED) && level.atLeast(TrustLevel.TRUSTED)) {
            return "player_back";
        }
        if (player.getHealth() < player.getMaxHealth() * 0.5F && record.tryCooldown("greet_hurt", now, 120)) {
            return level == TrustLevel.STRANGER ? "hurt_0" : "greet_hurt";
        }
        if (record.clearFlag(PlayerRecord.GRUDGE)) {
            return "greet_grudge";
        }
        if (record.clearFlag(PlayerRecord.RESCUED)) {
            return "recall_rescue";
        }
        for (String memory : List.of("sky_warm", "sky_burn", "home_you")) {
            if (record.hasFlag(memory) && record.isReady("recall", now) && record.setFlag("recalled_" + memory)) {
                record.startCooldown("recall", now, 1200);
                return "recall_" + memory;
            }
        }
        String mood = dragon.feelings().topic();
        return level.atLeast(TrustLevel.ACQUAINTANCE) && !mood.isEmpty() && player.getRandom().nextInt(2) == 0 ? mood : "greet_" + level.ordinal();
    }

    private static void end(ServerPlayer player) {
        if (SESSIONS.remove(player.getUUID()) != null) {
            GuardianNetwork.sendDialogue(player, new DialogueView(-1, Component.empty(), "", List.of(), List.of(), 0));
        }
    }

    public static void closeAll(MinecraftServer server) {
        for (UUID id : List.copyOf(SESSIONS.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                end(player);
            }
        }
        SESSIONS.clear();
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            Session session = SESSIONS.get(player.getUUID());
            if (session != null && (session.dragon.isRemoved() || !player.isAlive() || session.dragon.level() != player.level()
                    || session.dragon.distanceTo(player) > MAX_DISTANCE || session.dragon.brain().rescue().isSaving(player))) {
                end(player);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SESSIONS.clear();
    }

    // ---- steps -----------------------------------------------------------------------------------------------------

    private static void speak(ServerPlayer player, String topic) {
        Session session = SESSIONS.get(player.getUUID());
        VoiceLines.Line line = Voice.say(player, topic);
        if (session != null && line != null) {
            session.line = line.id();
        }
    }

    private static void show(ServerPlayer player, String name) {
        if (name.equals(QUESTS)) {
            showQuests(player);
            return;
        }
        DialogueNode node = DialogueManager.node(name);
        if (node == null) {
            LOGGER.error("Unknown dialogue node {}", name);
            end(player);
            return;
        }
        PlayerRecord record = GuardianData.of(player);
        if (!node.voice().isEmpty()) {
            speak(player, node.voice().replace("{level}", Integer.toString(record.level().ordinal())));
        }
        List<Choice> choices = new ArrayList<>();
        for (DialogueNode.Option option : node.options()) {
            if (option.isVisible(record)) {
                DialogueView.Style style = option.actions().contains("war") || option.next().equals("war_confirm") ? DialogueView.Style.HOSTILE
                        : option.actions().contains("bye") || option.next().equals(MENU) ? DialogueView.Style.QUIET
                        : option.next().equals(QUESTS) ? DialogueView.Style.QUEST : DialogueView.Style.NORMAL;
                choices.add(new Choice(Component.translatable(option.text()), style, () -> follow(player, option)));
            }
        }
        present(player, List.of(), choices);
    }

    private static void present(ServerPlayer player, List<Component> details, List<Choice> choices) {
        Session session = SESSIONS.get(player.getUUID());
        if (session != null) {
            session.choices = List.copyOf(choices);
            PlayerRecord record = GuardianData.of(player);
            GuardianNetwork.sendDialogue(player, new DialogueView(session.dragon.getId(), Voice.speaker(record), session.line, details,
                    choices.stream().map(choice -> new DialogueView.Option(choice.label, choice.style)).toList(), record.trust()));
        }
    }

    /** An answer of a client. */
    public static void choose(ServerPlayer player, int answer) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        if (answer == LEAVE) {
            boolean known = GuardianData.of(player).hasFlag(PlayerRecord.MET);
            SESSIONS.remove(player.getUUID());
            if (session.onLeave != null) {
                session.onLeave.run();
                return;
            }
            if (known) {
                Voice.remark(player, "bye_" + Trust.level(player).ordinal(), 10);
            }
        } else if (answer >= 0 && answer < session.choices.size()) {
            session.choices.get(answer).action.run();
        }
    }

    private static void follow(ServerPlayer player, DialogueNode.Option option) {
        String next = option.next();
        Session session = SESSIONS.get(player.getUUID());
        for (String action : option.actions()) {
            String[] parts = action.split(":", 2);
            PlayerRecord record = GuardianData.of(player);
            switch (parts[0]) {
                case "war" -> {
                    DragonManager.startWar(player, record.level().atLeast(TrustLevel.ACQUAINTANCE) ? "war_betray" : "war_start");
                    return;
                }
                case "peace" -> {
                    makePeace(player);
                    if (record.hasFlag(PlayerRecord.FOUGHT)) {
                        next = "peace_return";
                    }
                }
                case "bye" -> {
                    end(player);
                    Voice.say(player, "bye_" + record.level().ordinal());
                    return;
                }
                case "heal" -> {
                    if (session != null) {
                        session.dragon.brain().requestHeal(player);
                    }
                }
                case "escort" -> {
                    boolean started = !record.clearFlag(PlayerRecord.ESCORT);
                    if (started) {
                        record.setFlag(PlayerRecord.ESCORT);
                        record.clearFlag(PlayerRecord.STAY);
                        record.clearFlag(PlayerRecord.SEATED);
                    }
                    end(player);
                    Voice.say(player, started ? "escort_on" : "escort_off");
                }
                case "sleep" -> {
                    end(player);
                    if (session != null) {
                        session.dragon.brain().sleep(player);
                    }
                    return;
                }
                case "ride" -> {
                    end(player);
                    if (session != null) {
                        session.dragon.brain().ride(player);
                    }
                    return;
                }
                case "cuddle" -> {
                    end(player);
                    if (session != null) {
                        session.dragon.brain().rest().begin(player, "cuddle_yes", true);
                    }
                    return;
                }
                case "rest" -> {
                    end(player);
                    if (session != null) {
                        session.dragon.brain().rest().begin(player, "rest_yes");
                    }
                    return;
                }
                case "play" -> {
                    end(player);
                    if (session != null) {
                        session.dragon.brain().play().begin(player, "play_yes");
                    }
                    return;
                }
                case "sit" -> {
                    end(player);
                    if (session != null) {
                        sit(player, session.dragon, record);
                    }
                    GuardianData.changed(player);
                    return;
                }
                case "feed" -> {
                    end(player);
                    if (session != null && !session.dragon.brain().feeding().offer(player)) {
                        Voice.say(player, "feed_empty");
                        player.displayClientMessage(Component.translatable("message.enderguardian.feed"), true);
                    }
                    return;
                }
                case "doll", "hug" -> {
                    end(player);
                    if (session != null) {
                        session.dragon.brain().play().begin(player, parts[0].equals("hug") ? Play.Kind.HUG : Play.Kind.DOLL, parts[0] + "_yes");
                    }
                    return;
                }
                case "hands" -> {
                    if (session != null) {
                        playHands(player, session.dragon, "rps_start", null);
                    }
                    return;
                }
                case "game" -> {
                    end(player);
                    if (session != null) {
                        MiniGames.start(player, session.dragon, GameKind.valueOf(parts[1].toUpperCase(Locale.ROOT)));
                    }
                    return;
                }
                case "song" -> {
                    ItemStack disc = new ItemStack(ModRegistry.ENDER_SONG.get());
                    if (!player.getInventory().add(disc)) {
                        player.drop(disc, false);
                    }
                    record.setFlag("song");
                }
                case "stay" -> {
                    boolean waits = !record.clearFlag(PlayerRecord.STAY);
                    record.clearFlag(PlayerRecord.SEATED);
                    if (waits) {
                        record.setFlag(PlayerRecord.STAY);
                        record.clearFlag(PlayerRecord.ESCORT);
                    }
                    end(player);
                    Voice.say(player, waits ? "stay_on" : "stay_off");
                }
                case "flag" -> record.setFlag(parts[1]);
                case "trust" -> Trust.change(player, Integer.parseInt(parts[1]));
                default -> LOGGER.error("Unknown dialogue action {}", action);
            }
        }
        GuardianData.changed(player);
        if (next.isEmpty()) {
            end(player);
        } else {
            show(player, next);
        }
    }

    /** She sits down at once and stays seated until she is told to get up. */
    public static void sit(ServerPlayer player, GuardianDragon dragon, PlayerRecord record) {
        boolean sits = !record.clearFlag(PlayerRecord.SEATED);
        if (sits) {
            record.setFlag(PlayerRecord.SEATED);
            record.setFlag(PlayerRecord.STAY);
            record.clearFlag(PlayerRecord.ESCORT);
            if (dragon.isGrounded()) {
                dragon.act(DragonAction.SIT, 100000);
            }
        } else {
            record.clearFlag(PlayerRecord.STAY);
            if (dragon.action() == DragonAction.SIT) {
                dragon.act(DragonAction.NONE, 0);
            }
        }
        Voice.say(player, sits ? "sit_on" : "sit_off");
    }

    // ---- her own questions -----------------------------------------------------------------------------------------

    /** A question without a node. Every answer ends the conversation unless it asks something again. */
    private static void ask(ServerPlayer player, GuardianDragon dragon, String topic, List<Component> details, List<Choice> answers, Runnable onLeave) {
        Session session = new Session(dragon);
        SESSIONS.put(player.getUUID(), session);
        speak(player, topic);
        session.onLeave = onLeave;
        present(player, details, answers.stream().map(answer -> new Choice(answer.label, answer.style, () -> {
            answer.action.run();
            if (SESSIONS.get(player.getUUID()) == session) {
                end(player);
            }
        })).toList());
    }

    public static void close(ServerPlayer player) {
        end(player);
    }

    /** "No" is an answer she does not accept, but nobody has to stay. */
    public static void demandRest(ServerPlayer player, GuardianDragon dragon) {
        Runnable refuse = () -> dragon.brain().rest().begin(player, "rest_force");
        ask(player, dragon, "rest_ask", List.of(), List.of(
                new Choice(Component.translatable("option.enderguardian.rest_yes"), DialogueView.Style.NORMAL, () -> dragon.brain().rest().begin(player, "rest_yes")),
                new Choice(Component.translatable("option.enderguardian.rest_no"), DialogueView.Style.QUIET, refuse)), refuse);
    }

    /** Rock, paper, scissors, as often as the player wants. */
    public static void playHands(ServerPlayer player, GuardianDragon dragon, String topic, @Nullable Play.Hand hers) {
        List<Choice> hands = new ArrayList<>();
        for (Play.Hand hand : Play.Hand.values()) {
            hands.add(new Choice(hand.title(), DialogueView.Style.QUEST, () -> {
                Play.Hand answer = Play.Hand.values()[dragon.getRandom().nextInt(3)];
                int result = hand.against(answer);
                if (result > 0 && GuardianData.of(player).tryCooldown("rps", player.level().getGameTime(), 300)) {
                    Trust.change(player, 1);
                }
                playHands(player, dragon, result > 0 ? "rps_lose" : result < 0 ? "rps_win" : "rps_draw", answer);
            }));
        }
        Runnable nothing = () -> {
        };
        hands.add(new Choice(Component.translatable("option.enderguardian.put_down"), DialogueView.Style.QUIET, nothing));
        ask(player, dragon, topic, hers == null ? List.of() : List.of(Component.translatable("gui.enderguardian.her_hand", hers.title())), hands, nothing);
    }

    public static void makePeace(ServerPlayer player) {
        GuardianData data = GuardianData.get(player.server);
        if (data.mode() == WorldMode.UNDECIDED) {
            data.setMode(WorldMode.PEACE);
        }
        GuardianData.of(player).setFlag(PlayerRecord.MET);
        GuardianData.changed(player);
        GuardianNetwork.syncProfile(player);
    }

    // ---- quests ----------------------------------------------------------------------------------------------------

    private static void showQuests(ServerPlayer player) {
        List<Choice> choices = new ArrayList<>();
        PlayerRecord record = GuardianData.of(player);
        boolean finished = false;
        for (Quest quest : QuestService.active(player)) {
            if (QuestService.isFinished(player, quest)) {
                finished = true;
                choices.add(new Choice(Component.translatable("gui.enderguardian.turn_in", quest.title()), DialogueView.Style.QUEST,
                        () -> turnIn(player, quest)));
            }
        }
        List<Quest> offers = QuestService.offers(player);
        for (Quest quest : offers) {
            choices.add(new Choice(Component.translatable("gui.enderguardian.quest_option",
                    Component.translatable("category.enderguardian." + quest.category()), quest.title()), DialogueView.Style.QUEST, () -> offer(player, quest)));
        }
        for (Quest quest : QuestService.active(player)) {
            if (!QuestService.isFinished(player, quest)) {
                choices.add(new Choice(Component.translatable("gui.enderguardian.abandon", quest.title()), DialogueView.Style.QUIET, () -> {
                    QuestService.abandon(player, quest);
                    showQuests(player);
                }));
            }
        }
        speak(player, finished ? "quest_ready" : !offers.isEmpty() ? "quest_board_" + record.level().ordinal()
                : QuestService.active(player).isEmpty() ? "no_quest" : "quest_wait");
        choices.add(new Choice(Component.translatable("option.enderguardian.back"), DialogueView.Style.QUIET, () -> show(player, MENU)));
        present(player, List.of(), choices);
    }

    private static void offer(ServerPlayer player, Quest quest) {
        speak(player, "q_" + quest.id().getPath() + "_give");
        present(player, List.of(Component.translatable("gui.enderguardian.goal", quest.goal()),
                Component.translatable("gui.enderguardian.reward", quest.rewardText())), List.of(
                new Choice(Component.translatable("gui.enderguardian.accept"), DialogueView.Style.QUEST, () -> {
                    if (QuestService.accept(player, quest)) {
                        end(player);
                    } else {
                        player.displayClientMessage(Component.translatable("message.enderguardian.too_many"), true);
                        show(player, MENU);
                    }
                }),
                new Choice(Component.translatable("gui.enderguardian.not_now"), DialogueView.Style.QUIET, () -> show(player, MENU))));
    }

    private static void turnIn(ServerPlayer player, Quest quest) {
        if (QuestService.turnIn(player, quest)) {
            speak(player, "q_" + quest.id().getPath() + "_done");
        }
        show(player, MENU);
    }

    // ---- the key ---------------------------------------------------------------------------------------------------

    /** The talk key: starts a conversation nearby, or calls her from further away. */
    public static void onKey(ServerPlayer player) {
        if (player.level().dimension() != Level.END) {
            player.displayClientMessage(Component.translatable("message.enderguardian.not_here"), true);
            return;
        }
        GuardianDragon dragon = DragonManager.dragonFor(player);
        if (dragon == null || isTalking(player) || !GuardianData.get(player.server).mode().isCalm()) {
            return;
        }
        boolean trusted = Trust.level(player).atLeast(TrustLevel.TRUSTED);
        if (dragon.distanceTo(player) < 16.0F) {
            open(player, dragon);
        } else if (trusted) {
            dragon.brain().comeTo(player);
            Voice.remark(player, "called", 5);
        } else {
            player.displayClientMessage(Component.translatable("message.enderguardian.far"), true);
        }
    }
}
