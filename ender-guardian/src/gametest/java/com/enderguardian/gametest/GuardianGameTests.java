package com.enderguardian.gametest;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.QuestProgress;
import com.enderguardian.data.WorldMode;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.Licks;
import com.enderguardian.entity.brain.Play;
import com.enderguardian.quest.Quest;
import com.enderguardian.quest.QuestManager;
import com.enderguardian.quest.QuestService;
import com.enderguardian.registry.ModRegistry;
import com.enderguardian.trust.Trust;
import com.enderguardian.trust.TrustLevel;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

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
}
