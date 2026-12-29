package com.enderguardian.gametest;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.QuestProgress;
import com.enderguardian.data.WorldMode;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.Food;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.Licks;
import com.enderguardian.entity.brain.Play;
import com.enderguardian.minigame.GameKind;
import com.enderguardian.minigame.MiniGames;
import com.enderguardian.quest.Quest;
import com.enderguardian.quest.QuestManager;
import com.enderguardian.quest.QuestService;
import com.enderguardian.registry.ModRegistry;
import com.enderguardian.trust.Trust;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.world.DragonManager;
import com.enderguardian.world.MemoryStoneBlock;
import com.enderguardian.world.PeaceEvents;
import com.enderguardian.world.SafeSpots;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.UUID;

/** Rules of the relationship. Every test has its own batch, because all of them share the state of the world. */
@GameTestHolder(EnderGuardian.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuardianGameTests {
    private static final String EMPTY = "empty";
    private static final BlockPos PLATFORM = new BlockPos(3000, 120, 3000);

    private GuardianGameTests() {
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-player"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static ServerLevel end(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(Level.END);
    }

    /** A player on a platform far away from everything in the End, in peace with her. */
    private static ServerPlayer visitor(GameTestHelper helper, int trust) {
        ServerPlayer player = player(helper);
        ServerLevel end = end(helper);
        for (BlockPos pos : BlockPos.betweenClosed(PLATFORM.offset(-12, -1, -12), PLATFORM.offset(12, -1, 12))) {
            end.setBlock(pos, Blocks.END_STONE.defaultBlockState(), 2);
        }
        player.teleportTo(end, PLATFORM.getX() + 0.5, PLATFORM.getY(), PLATFORM.getZ() + 0.5, 0.0F, 0.0F);
        player.setOnGround(true);
        GuardianData.get(player.server).setMode(WorldMode.PEACE);
        GuardianData.of(player).setFlag(PlayerRecord.MET);
        GuardianData.of(player).setTrust(trust);
        return player;
    }

    /** The dragon beside this player. Test players load no chunks, so that has to be done for them. */
    private static GuardianDragon guardian(ServerPlayer player) {
        GuardianDragon dragon = DragonManager.dragonFor(player);
        if (dragon == null) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    player.serverLevel().setChunkForced((PLATFORM.getX() >> 4) + x, (PLATFORM.getZ() >> 4) + z, true);
                }
            }
            DragonManager.arrive(player, 12.0);
        }
        check(dragon != null, "She did not come");
        return dragon;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        player.server.getPlayerList().remove(player);
        DragonManager.reset(helper.getLevel().getServer(), WorldMode.UNDECIDED);
        helper.succeed();
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new GameTestAssertException(message);
        }
    }

    private static Quest quest(String name) {
        Quest quest = QuestManager.get(EnderGuardian.id(name));
        check(quest != null, "Quest " + name + " is missing");
        return quest;
    }

    @GameTest(template = EMPTY, batch = "levels")
    public static void trustHasLevelsAndLimits(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 0);
        check(Trust.level(player) == TrustLevel.STRANGER, "A new player is no stranger");
        Trust.change(player, 15);
        check(Trust.level(player) == TrustLevel.ACQUAINTANCE, "15 is not an acquaintance");
        Trust.change(player, 500);
        check(GuardianData.of(player).trust() == TrustLevel.MAX && Trust.level(player) == TrustLevel.GUARDIAN, "The upper limit is wrong");
        Trust.change(player, -500);
        check(GuardianData.of(player).trust() == 0, "Trust became negative");
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "saving")
    public static void everythingIsSaved(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 47);
        PlayerRecord record = GuardianData.of(player);
        record.wake(PLATFORM);
        record.completed().add(EnderGuardian.id("heart"));
        QuestProgress progress = new QuestProgress();
        progress.value = 2;
        record.quests().put(EnderGuardian.id("line"), progress);
        GuardianData loaded = GuardianData.load(GuardianData.get(player.server).save(new CompoundTag()));
        PlayerRecord copy = loaded.record(player.getUUID());
        check(loaded.mode() == WorldMode.PEACE, "The mode of the world was lost");
        check(copy.trust() == 47 && copy.hasFlag(PlayerRecord.MET) && copy.memories() == 1, "Trust, flags or memories were lost");
        check(copy.completed().contains(EnderGuardian.id("heart")) && copy.quests().get(EnderGuardian.id("line")).value == 2, "Quests were lost");
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "offers")
    public static void harderQuestsNeedTrust(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 0);
        check(QuestManager.all().size() == 21, "Expected 21 quests, not " + QuestManager.all().size());
        check(QuestService.offers(player).stream().allMatch(quest -> quest.level() == 0), "A stranger is offered too much");
        check(!QuestService.accept(player, quest("wings")), "A stranger accepted the hardest quest");
        check(QuestService.accept(player, quest("heart")), "A stranger cannot accept the first quest");
        check(!QuestService.turnIn(player, quest("heart")), "An unfinished quest was rewarded");
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "delivery")
    public static void deliveryTakesItemsAndGivesRewardsOnce(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 20);
        for (String name : new String[]{"heart", "gate", "eyes"}) {
            GuardianData.of(player).completed().add(EnderGuardian.id(name));
        }
        Quest chorus = quest("chorus");
        check(QuestService.offers(player).contains(chorus), "The delivery is not offered: " + QuestService.offers(player).stream().map(Quest::id).toList());
        check(QuestService.accept(player, chorus), "The delivery cannot be accepted");
        int needed = chorus.objective().count();
        for (var item : new Item[]{Items.CHORUS_FRUIT, Items.POPPED_CHORUS_FRUIT, Items.CHORUS_FLOWER}) {
            player.getInventory().add(new ItemStack(item, Math.min(64, needed)));
        }
        check(QuestService.isFinished(player, chorus), "The items are not counted");
        int before = GuardianData.of(player).trust();
        check(QuestService.turnIn(player, chorus), "The delivery was refused");
        check(GuardianData.of(player).trust() == before + chorus.trust(), "Trust did not grow by " + chorus.trust());
        check(!QuestService.turnIn(player, chorus), "The same quest was rewarded twice");
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "strikes")
    public static void warComesAfterThreeWarnings(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 50);
        GuardianDragon dragon = ModRegistry.GUARDIAN_DRAGON.get().create(end(helper));
        for (int blow = 0; blow < 4; blow++) {
            GuardianData.of(player).startCooldown("struck", end(helper).getGameTime(), 0);
            check(GuardianData.get(player.server).mode() == WorldMode.PEACE, "War after " + blow + " blows");
            PeaceEvents.onDragonStruck(dragon, player);
        }
        check(GuardianData.get(player.server).mode() == WorldMode.WAR, "Still peace after four blows");
        check(GuardianData.of(player).trust() == 0, "Trust survived the war");
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "memory")
    public static void everyStoneWakesOnce(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 40);
        MemoryStoneBlock.touch(player, PLATFORM.above(3));
        MemoryStoneBlock.touch(player, PLATFORM.above(3));
        check(GuardianData.of(player).memories() == 1, "One stone counted " + GuardianData.of(player).memories() + " times");
        MemoryStoneBlock.touch(player, PLATFORM.above(4));
        check(GuardianData.of(player).memories() == 2, "The second stone is silent");
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "safety")
    public static void playersAreOnlyPutDownWhereTheyCanStand(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 95);
        ServerLevel end = end(helper);
        check(SafeSpots.isSafe(end, PLATFORM), "The platform is not safe");
        check(!SafeSpots.isSafe(end, PLATFORM.offset(12, 0, 0)), "The edge counts as safe");
        check(!SafeSpots.isSafe(end, PLATFORM.offset(20, 0, 0)), "The void counts as safe");
        player.teleportTo(end, PLATFORM.getX() + 18.5, PLATFORM.getY() - 60.0, PLATFORM.getZ() + 0.5, 0.0F, 0.0F);
        Vec3 spot = SafeSpots.lastSafe(player);
        check(SafeSpots.isSafe(end, BlockPos.containing(spot)), "An unsafe place was chosen: " + spot);
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "answers")
    public static void onlyOfferedAnswersCount(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 0);
        GuardianData.of(player).clearFlag(PlayerRecord.MET);
        GuardianData.get(player.server).setMode(WorldMode.UNDECIDED);
        DialogueService.choose(player, 0);
        check(GuardianData.get(player.server).mode() == WorldMode.UNDECIDED, "An answer without a conversation had an effect");
        GuardianDragon dragon = ModRegistry.GUARDIAN_DRAGON.get().create(end(helper));
        dragon.moveTo(player.position().add(6.0, 0.0, 0.0));
        DialogueService.open(player, dragon);
        DialogueService.choose(player, 77);
        check(DialogueService.isTalking(player) && GuardianData.get(player.server).mode() == WorldMode.UNDECIDED, "An invented answer had an effect");
        DialogueService.choose(player, 1);
        check(GuardianData.get(player.server).mode() == WorldMode.PEACE && GuardianData.of(player).hasFlag(PlayerRecord.MET), "Peace was not made");
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "licks")
    public static void scratchesNeedOneLickAndWoundsThree(GameTestHelper helper) {
        for (DragonAction action : DragonAction.values()) {
            int touches = 0;
            for (int time = 0; time < Licks.length(action); time++) {
                if (Licks.touches(action, time)) {
                    check(Licks.stroke(action, time) > 0.0F, "The tongue is not out when it touches");
                    touches++;
                }
            }
            check(touches == (action == DragonAction.HEAL ? 3 : action == DragonAction.LICK || action == DragonAction.PLAY_LICK ? 1 : 0), action + " touches " + touches + " times");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "hands")
    public static void rockPaperScissorsIsFair(GameTestHelper helper) {
        check(Play.Hand.ROCK.against(Play.Hand.SCISSORS) == 1 && Play.Hand.PAPER.against(Play.Hand.ROCK) == 1
                && Play.Hand.SCISSORS.against(Play.Hand.PAPER) == 1, "A winning hand does not win");
        for (Play.Hand mine : Play.Hand.values()) {
            for (Play.Hand hers : Play.Hand.values()) {
                check(mine.against(hers) == -hers.against(mine), mine + " against " + hers + " has two results");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "saved")
    public static void flightTimeAndGardenAreSaved(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 95);
        PlayerRecord record = GuardianData.of(player);
        record.setFlown(41);
        record.fly();
        GuardianData data = GuardianData.get(player.server);
        BlockPos root = PLATFORM.offset(1, 1, 1);
        data.garden().add(root);
        GuardianData copy = GuardianData.load(data.save(new CompoundTag()));
        data.garden().remove(root);
        check(copy.garden().contains(root), "She forgot her garden");
        check(copy.record(player.getUUID()).flown() == 42, "The time in the air was lost");
        record.refresh();
        check(record.flown() == 0, "Sleep did not help");
        leave(helper, player);
    }

    @GameTest(template = EMPTY, batch = "food")
    public static void sheKnowsWhatIsGood(GameTestHelper helper) {
        Map<Item, Food> expected = Map.of(Items.CHORUS_FRUIT, Food.CHORUS, Items.GOLDEN_CARROT, Food.GOLDEN, Items.COOKED_BEEF, Food.MEAT,
                Items.CHICKEN, Food.MEAT, Items.SALMON, Food.FISH, Items.COOKIE, Food.SWEET, Items.MUSHROOM_STEW, Food.SOUP, Items.BREAD, Food.PLAIN,
                Items.ROTTEN_FLESH, Food.BAD, Items.PUFFERFISH, Food.BAD);
        expected.forEach((item, food) -> check(Food.of(new ItemStack(item)) == food, item + " is " + Food.of(new ItemStack(item))));
        check(!Food.isFood(new ItemStack(Items.STONE)) && !Food.isFood(ItemStack.EMPTY), "She eats stones");
        check(Food.leftover(new ItemStack(Items.MUSHROOM_STEW)).is(Items.BOWL) && Food.leftover(new ItemStack(Items.HONEY_BOTTLE)).is(Items.GLASS_BOTTLE),
                "Bowl or bottle is lost");
        helper.succeed();
    }

    /** The whole way: she comes, takes one piece out of the hand and shows what she thinks of it. */
    @GameTest(template = EMPTY, batch = "feeding", timeoutTicks = 900)
    public static void sheEatsFromTheHand(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 50);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHORUS_FRUIT, 5));
        boolean[] offered = new boolean[1];
        helper.succeedWhen(() -> {
            GuardianDragon dragon = guardian(player);
            if (!offered[0]) {
                dragon.moveTo(PLATFORM.getX() + 0.5, PLATFORM.getY(), PLATFORM.getZ() + 10.5, 180.0F, 0.0F);
                offered[0] = dragon.brain().feeding().offer(player);
                check(offered[0], "She refused chorus fruit");
            }
            check(player.getMainHandItem().getCount() == 4 && dragon.action() == DragonAction.DELIGHT, "Not eaten yet: " + player.getMainHandItem() + " " + dragon.action() + " " + dragon.position() + " grounded " + dragon.isGrounded());
            check(dragon.mood() == Emotion.EXCITED && GuardianData.of(player).trust() > 50, "Her favorite food did not please her");
            player.server.getPlayerList().remove(player);
            DragonManager.reset(helper.getLevel().getServer(), WorldMode.UNDECIDED);
        });
    }

    @GameTest(template = EMPTY, batch = "seat", timeoutTicks = 900)
    public static void sheSitsUntilSheIsToldToGetUp(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 50);
        int[] seated = new int[1];
        helper.succeedWhen(() -> {
            GuardianDragon dragon = guardian(player);
            PlayerRecord record = GuardianData.of(player);
            if (!record.hasFlag(PlayerRecord.SEATED)) {
                DialogueService.sit(player, dragon, record);
            }
            seated[0] = dragon.action() == DragonAction.SIT && dragon.isGrounded() ? seated[0] + 1 : 0;
            check(seated[0] > 100, "She does not stay seated: " + seated[0] + " " + dragon.action() + " grounded " + dragon.isGrounded() + " " + dragon.position() + " passenger " + player.isPassenger());
            DialogueService.sit(player, dragon, record);
            check(!record.hasFlag(PlayerRecord.SEATED) && !record.hasFlag(PlayerRecord.STAY) && dragon.action() != DragonAction.SIT, "She cannot get up");
            player.server.getPlayerList().remove(player);
            DragonManager.reset(helper.getLevel().getServer(), WorldMode.UNDECIDED);
        });
    }

    /** Nobody can move for her, move twice or do something that is not allowed. */
    @GameTest(template = EMPTY, batch = "board", timeoutTicks = 900)
    public static void boardGamesFollowTheRules(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 50);
        boolean[] started = new boolean[1];
        helper.succeedWhen(() -> {
            GuardianDragon dragon = guardian(player);
            if (!started[0]) {
                started[0] = true;
                MiniGames.start(player, dragon, GameKind.CHESS);
                check(MiniGames.isPlaying(player) && MiniGames.partnerOf(dragon) == player, "The game did not begin");
                MiniGames.answer(player, 52 | 28 << 6);
                check(MiniGames.movesOf(player) == 0, "A pawn jumped three fields");
                MiniGames.answer(player, 52 | 36 << 6);
                check(MiniGames.movesOf(player) == 1, "e4 was refused");
                MiniGames.answer(player, 12 | 28 << 6);
                check(MiniGames.movesOf(player) == 1, "The player moved her pawn");
            }
            check(MiniGames.movesOf(player) == 2, "She has not answered yet");
            MiniGames.answer(player, MiniGames.LEAVE);
            check(!MiniGames.isPlaying(player), "The game did not end");
            player.server.getPlayerList().remove(player);
            DragonManager.reset(helper.getLevel().getServer(), WorldMode.UNDECIDED);
        });
    }

    /** At the second blow she picks the culprit up, scolds and sets the player down unharmed. */
    @GameTest(template = EMPTY, batch = "scold", timeoutTicks = 1500)
    public static void secondBlowGetsScolded(GameTestHelper helper) {
        ServerPlayer player = visitor(helper, 95);
        int[] state = new int[1];
        helper.succeedWhen(() -> {
            GuardianDragon dragon = guardian(player);
            if (state[0] == 0) {
                dragon.moveTo(PLATFORM.getX() + 0.5, PLATFORM.getY(), PLATFORM.getZ() + 8.5, 180.0F, 0.0F);
                state[0] = 1;
                dragon.brain().play().begin(player, Play.Kind.SCOLD, "");
            }
            if (player.getVehicle() == dragon && dragon.action() == DragonAction.SCOLD) {
                state[0] = 2;
            }
            check(state[0] == 2 && !player.isPassenger(), "Not scolded and released yet: " + dragon.action());
            check(player.getHealth() == player.getMaxHealth() && dragon.mood() == Emotion.ANNOYED, "Hurt, or she is not annoyed");
            player.server.getPlayerList().remove(player);
            DragonManager.reset(helper.getLevel().getServer(), WorldMode.UNDECIDED);
        });
    }
}
