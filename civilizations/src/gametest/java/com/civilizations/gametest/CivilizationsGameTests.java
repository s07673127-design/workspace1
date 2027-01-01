package com.civilizations.gametest;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.api.Profession;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.CitizenEvents;
import com.civilizations.citizen.Gender;
import com.civilizations.citizen.Memory;
import com.civilizations.config.CommonConfig;
import com.civilizations.data.CivilizationData;
import com.civilizations.data.PlayerRecord;
import com.civilizations.dialogue.Attention;
import com.civilizations.dialogue.DialogueService;
import com.civilizations.ender.EndermanElder;
import com.civilizations.ender.EnderVoices;
import com.civilizations.ender.EyeContact;
import com.civilizations.piglin.Duels;
import com.civilizations.piglin.PiglinRelations;
import com.civilizations.quest.Quest;
import com.civilizations.quest.QuestManager;
import com.civilizations.quest.QuestService;
import com.civilizations.quest.QuestView;
import com.civilizations.registry.ModRegistry;
import com.civilizations.reputation.Reputation;
import com.civilizations.trade.TradeManager;
import com.civilizations.trade.TradeMenu;
import com.civilizations.trade.TradeOffer;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Run with {@code ./gradlew runGameTestServer}. Real server players and real mobs. */
@GameTestHolder(Civilizations.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CivilizationsGameTests {
    private static final Civilization PIGLIN = BuiltinContent.PIGLIN;
    private static final Civilization ENDERMAN = BuiltinContent.ENDERMAN;

    // ---- identity --------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void vanillaMobsGetAPersistentIdentity(GameTestHelper helper) {
        Piglin piglin = helper.spawn(EntityType.PIGLIN, 2, 2, 2);
        Citizen citizen = Citizen.get(piglin);
        helper.assertTrue(citizen != null && citizen.profession() != null && !citizen.name().isEmpty(), "identity");
        helper.assertTrue(PIGLIN.id().equals(citizen.profession().civilization()), "own professions only");
        CitizenEvents.assign(piglin, BuiltinContent.PIGLIN_ELDER, Gender.FEMALE, false);
        UUID someone = UUID.randomUUID();
        citizen.remember(someone, Memory.TRADED);
        String name = citizen.name();
        CompoundTag saved = new CompoundTag();
        piglin.save(saved);
        piglin.discard();
        Mob loaded = (Mob) EntityType.create(saved, helper.getLevel()).orElseThrow();
        helper.getLevel().addFreshEntity(loaded);
        Citizen again = Citizen.get(loaded);
        helper.assertTrue(loaded.getType() == EntityType.PIGLIN && again.is(BuiltinContent.PIGLIN_ELDER)
                && again.storedGender() == Gender.FEMALE && again.name().equals(name), "same individual after loading");
        helper.assertTrue(again.remembers(someone, Memory.TRADED) && !again.remembers(someone, Memory.KILLED), "memory");
        helper.assertTrue(loaded.hasCustomName(), "important citizens have visible names");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void allProfessionsAndGendersAppear(GameTestHelper helper) {
        Set<Profession> seen = new HashSet<>();
        Set<Gender> genders = new HashSet<>();
        for (int i = 0; i < 600; i++) {
            Mob mob = i % 3 == 0 ? EntityType.ENDERMAN.create(helper.getLevel()) : EntityType.PIGLIN.create(helper.getLevel());
            mob.setPos(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
            helper.getLevel().addFreshEntity(mob);
            seen.add(Citizen.get(mob).profession());
            genders.add(Citizen.get(mob).storedGender());
            mob.discard();
        }
        for (Profession profession : CivilizationsApi.professions(PIGLIN)) {
            helper.assertTrue(seen.contains(profession), "missing " + profession.id());
        }
        helper.assertTrue(!seen.contains(BuiltinContent.ENDER_ELDER), "Enderman Elders are an own rare entity");
        helper.assertTrue(genders.equals(Set.of(Gender.MALE, Gender.FEMALE)), "genders");
        helper.succeed();
    }

    // ---- reputation ------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void reputationsAreIndependentClampedAndSaved(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        near(helper, Reputation.get(player, PIGLIN), 20.0, "start");
        Reputation.add(player, PIGLIN, 45.0);
        near(helper, Reputation.get(player, PIGLIN), 65.0, "gain");
        near(helper, Reputation.get(player, ENDERMAN), 20.0, "the other civilization does not care");
        helper.assertTrue(Reputation.level(player, PIGLIN) == 3, "friend");
        Reputation.add(player, ENDERMAN, -500.0);
        near(helper, Reputation.get(player, ENDERMAN), 0.0, "lower limit");
        Reputation.add(player, PIGLIN, 500.0);
        near(helper, Reputation.get(player, PIGLIN), 100.0, "upper limit");
        Reputation.remember(player, PIGLIN, Memory.FREED_CAPTIVE);
        CivilizationData data = CivilizationData.load(CivilizationData.get(player.server).save(new CompoundTag()));
        PlayerRecord record = data.record(player.getUUID());
        near(helper, record.reputation(PIGLIN), 100.0, "saved");
        near(helper, record.reputation(ENDERMAN), 0.0, "saved");
        helper.assertTrue(record.memories(PIGLIN).get(Memory.FREED_CAPTIVE) == 1, "saved memory");
        int[] starts = {0, 20, 40, 60, 80, 95};
        for (int i = 0; i < starts.length; i++) {
            helper.assertTrue(PIGLIN.level(starts[i]) == i && (i == 0 || PIGLIN.level(starts[i] - 0.1) == i - 1), "level " + i);
        }
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void attackingPeacefulCitizensCostsReputation(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Piglin piglin = piglin(helper, BuiltinContent.MINER, Gender.MALE);
        piglin.hurt(player.damageSources().playerAttack(player), 1.0F);
        near(helper, Reputation.get(player, PIGLIN), 17.0, "attack");
        piglin.invulnerableTime = 0;
        piglin.hurt(player.damageSources().playerAttack(player), 1.0F);
        near(helper, Reputation.get(player, PIGLIN), 17.0, "one fight counts once");
        piglin.invulnerableTime = 0;
        piglin.hurt(player.damageSources().playerAttack(player), 1000.0F);
        near(helper, Reputation.get(player, PIGLIN), 9.0, "kill");
        near(helper, Reputation.get(player, ENDERMAN), 20.0, "Endermen do not care");
        EnderMan attacker = enderman(helper, BuiltinContent.WANDERER);
        attacker.setTarget(player);
        attacker.hurt(player.damageSources().playerAttack(player), 1000.0F);
        near(helper, Reputation.get(player, ENDERMAN), 20.0, "self-defence is free");
        end(helper, player);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void enemiesAreHuntedAndFriendsNeedNoGold(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Piglin piglin = piglin(helper, BuiltinContent.GUARD, Gender.MALE);
        set(player, PIGLIN, 65.0);
        helper.assertTrue(ForgeHooks.onLivingChangeTarget(piglin, player,
                LivingChangeTargetEvent.LivingTargetType.BEHAVIOR_TARGET).isCanceled(),
                "a friend without gold is not attacked");
        set(player, PIGLIN, 5.0);
        ticks(player, 45);
        helper.assertTrue(PiglinRelations.isAngryAt(piglin, player), "an enemy is attacked");
        helper.assertFalse(ForgeHooks.onLivingChangeTarget(piglin, player,
                LivingChangeTargetEvent.LivingTargetType.BEHAVIOR_TARGET).isCanceled(), "attack allowed");
        end(helper, player);
    }

    // ---- duels -----------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void aWonDuelWaitsForTheDecisionAndReleaseIsRemembered(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Piglin warrior = piglin(helper, BuiltinContent.WARRIOR, Gender.MALE);
        Piglin guard = piglin(helper, BuiltinContent.GUARD, Gender.MALE);
        DialogueService.choose(player, warrior.getId(), "release");
        DialogueService.choose(player, warrior.getId(), "execute");
        near(helper, Reputation.get(player, PIGLIN), 20.0, "no decision without a duel");
        DialogueService.choose(player, warrior.getId(), "duel_accept");
        helper.assertTrue(Duels.of(player) != null && !Duels.of(player).isWon() && PiglinRelations.isAngryAt(warrior, player), "duel");
        PiglinRelations.anger(guard, player);
        helper.assertFalse(player.hurt(player.damageSources().mobAttack(guard), 5.0F), "nobody interferes");
        helper.assertTrue(player.hurt(player.damageSources().mobAttack(warrior), 1.0F), "the warrior fights");
        DialogueService.choose(player, warrior.getId(), "release");
        helper.assertTrue(Duels.of(player) != null, "no decision before the victory");
        warrior.invulnerableTime = 0;
        warrior.hurt(player.damageSources().playerAttack(player), 1000.0F);
        helper.assertTrue(warrior.isAlive() && Duels.of(player).isWon(), "the warrior is not killed by the duel");
        near(helper, Reputation.get(player, PIGLIN), 20.0, "no reputation before the decision");
        warrior.invulnerableTime = 0;
        helper.assertFalse(warrior.hurt(player.damageSources().playerAttack(player), 1000.0F), "defeated warriors cannot be hit");
        DialogueService.choose(player, warrior.getId(), "release");
        Citizen citizen = Citizen.get(warrior);
        helper.assertTrue(warrior.isAlive() && Duels.of(player) == null, "released");
        near(helper, Reputation.get(player, PIGLIN), 32.0, "release");
        helper.assertTrue(citizen.remembers(player.getUUID(), Memory.RELEASED_WARRIOR), "remembered");
        helper.assertFalse(PiglinRelations.isAngryAt(warrior, player), "at peace");
        helper.assertFalse(Duels.canChallenge(player, warrior, citizen), "cannot be repeated with the same warrior");
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void executingTheDefeatedIsWitnessed(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        set(player, PIGLIN, 50.0);
        Piglin warrior = piglin(helper, BuiltinContent.WARRIOR, Gender.FEMALE);
        Piglin guard = piglin(helper, BuiltinContent.GUARD, Gender.MALE);
        Piglin elder = piglin(helper, BuiltinContent.PIGLIN_ELDER, Gender.FEMALE);
        Duels.start(player, warrior);
        warrior.hurt(player.damageSources().playerAttack(player), 1000.0F);
        helper.assertTrue(warrior.isAlive(), "alive until decided");
        DialogueService.choose(player, warrior.getId(), "execute");
        helper.assertTrue(warrior.isDeadOrDying() && Duels.of(player) == null, "killed");
        near(helper, Reputation.get(player, PIGLIN), 35.0, "exactly one penalty");
        helper.assertTrue(PiglinRelations.isAngryAt(guard, player), "guards react");
        helper.assertTrue(Citizen.get(elder).remembers(player.getUUID(), Memory.EXECUTED_WARRIOR), "the Elder remembers");
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void losingADuelDoesNotKill(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Piglin warrior = piglin(helper, BuiltinContent.WARRIOR, Gender.MALE);
        Duels.start(player, warrior);
        player.hurt(player.damageSources().mobAttack(warrior), 1000.0F);
        helper.assertTrue(player.isAlive() && player.getHealth() >= 1.0F, "alive");
        helper.assertTrue(Duels.of(player) == null && !PiglinRelations.isAngryAt(warrior, player), "over");
        near(helper, Reputation.get(player, PIGLIN), 20.0, "no loss");
        Duels.start(player, warrior);
        player.hurt(player.damageSources().fellOutOfWorld(), 1000.0F);
        helper.assertTrue(player.isDeadOrDying() && Duels.of(player) == null, "other deaths stay deaths and end the duel");
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void captivesCanBeFreed(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Piglin captive = piglin(helper, BuiltinContent.HUNTER, Gender.FEMALE);
        CitizenEvents.assign(captive, BuiltinContent.HUNTER, Gender.FEMALE, true);
        helper.assertTrue(captive.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0, "tied");
        DialogueService.choose(player, captive.getId(), "trade");
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "captives do not trade");
        DialogueService.choose(player, captive.getId(), "free");
        DialogueService.choose(player, captive.getId(), "free");
        near(helper, Reputation.get(player, PIGLIN), 28.0, "once");
        helper.assertTrue(!Citizen.get(captive).isCaptive()
                && captive.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.0, "free");
        end(helper, player);
    }

    // ---- trading ---------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void everyCitizenHasFittingTrades(GameTestHelper helper) {
        for (Civilization civilization : List.of(PIGLIN, ENDERMAN)) {
            Mob mob = civilization == PIGLIN ? helper.spawn(EntityType.PIGLIN, 2, 2, 2) : helper.spawn(EntityType.ENDERMAN, 2, 2, 2);
            Citizen citizen = Citizen.get(mob);
            for (Profession profession : CivilizationsApi.professions(civilization)) {
                Set<String> perGender = new HashSet<>();
                for (Gender gender : List.of(Gender.MALE, Gender.FEMALE)) {
                    citizen.identify(profession, gender, "Test", 42L, false);
                    List<TradeOffer> offers = TradeManager.offersOf(citizen);
                    helper.assertTrue(offers.equals(TradeManager.offersOf(citizen)), "stable");
                    perGender.add(offers.stream().map(TradeOffer::id).toList().toString());
                    for (int level = 1; level <= 5; level++) {
                        int wanted = level;
                        helper.assertTrue(offers.stream().anyMatch(offer -> civilization.level(offer.reputation()) == wanted),
                                profession.id() + " " + gender + " has nothing at level " + level);
                    }
                    helper.assertTrue(offers.size() < TradeMenu.TRADE_ALL, "fits the button ids");
                }
                helper.assertTrue(perGender.size() == 2, profession.id() + " sells the same as male and female");
            }
            mob.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tradesNeedReputationGoldAndStock(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Piglin merchant = piglin(helper, BuiltinContent.MERCHANT, Gender.FEMALE);
        set(player, PIGLIN, 20.0);
        DialogueService.choose(player, merchant.getId(), "trade");
        helper.assertTrue(player.containerMenu instanceof TradeMenu, "strangers may trade");
        TradeMenu menu = (TradeMenu) player.containerMenu;
        ServerPlayer other = player(helper);
        helper.assertFalse(TradeMenu.open(other, merchant, false), "one customer at a time");
        int open = 0;
        int locked = -1;
        for (int i = 0; i < menu.offers().size(); i++) {
            if (menu.offers().get(i).reputation() == 60) {
                locked = i;
            }
        }
        TradeOffer offer = menu.offers().get(open);
        helper.assertFalse(menu.clickMenuButton(player, open), "no gold, no trade");
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        helper.assertFalse(menu.clickMenuButton(player, locked), "locked by reputation");
        helper.assertFalse(menu.clickMenuButton(player, 127), "bad index");
        helper.assertTrue(menu.clickMenuButton(player, open), "trade");
        helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 64 - offer.cost().getCount()
                && player.getInventory().countItem(offer.result().getItem()) == offer.result().getCount(), "exchange");
        menu.clickMenuButton(player, open + TradeMenu.TRADE_ALL);
        helper.assertTrue(menu.left(open) == 0 && player.getInventory().countItem(Items.GOLD_INGOT)
                == 64 - offer.cost().getCount() * offer.uses(), "sells the whole stock");
        helper.assertFalse(menu.clickMenuButton(player, open), "sold out");
        near(helper, Reputation.get(player, PIGLIN), 20.0 + 0.2 * offer.uses(), "trading builds trust slowly");
        set(player, PIGLIN, 60.0);
        player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 64));
        player.getInventory().add(new ItemStack(Items.BOOK, 4));
        helper.assertTrue(menu.clickMenuButton(player, locked), "unlocked for a friend");
        helper.assertTrue(menu.stillValid(player), "still talking");
        merchant.hurt(other.damageSources().playerAttack(other), 1.0F);
        helper.assertFalse(menu.stillValid(player), "an attack interrupts the trade");
        player.closeContainer();
        helper.assertTrue(Citizen.get(merchant).customer() == null, "free for the next customer");
        end(helper, other);
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void repairAndGifts(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Piglin smith = piglin(helper, BuiltinContent.BLACKSMITH, Gender.MALE);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(sword.getMaxDamage() / 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        DialogueService.choose(player, smith.getId(), "repair");
        helper.assertTrue(player.getMainHandItem().isDamaged(), "costs gold");
        player.getInventory().add(new ItemStack(Items.GOLD_INGOT, 10));
        DialogueService.choose(player, smith.getId(), "repair");
        helper.assertTrue(!player.getMainHandItem().isDamaged() && player.getInventory().countItem(Items.GOLD_INGOT) == 6, "repaired");
        DialogueService.choose(player, smith.getId(), "gift");
        DialogueService.choose(player, smith.getId(), "gift");
        helper.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 3, "one gift");
        near(helper, Reputation.get(player, PIGLIN), 21.0, "gift");
        end(helper, player);
    }

    // ---- eye contact -----------------------------------------------------------------------------------------------

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void eyeContactOpensTradingOnlyWithReputationAndADirectLook(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        EnderMan enderman = enderman(helper, BuiltinContent.SCHOLAR);
        player.teleportTo(enderman.getX(), enderman.getY(), enderman.getZ() + 3.0);
        lookAt(player, enderman.getEyePosition());
        set(player, ENDERMAN, 39.0);
        ticks(player, 40);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "not without reputation");
        helper.assertFalse(ForgeHooks.shouldSuppressEnderManAnger(enderman, player, ItemStack.EMPTY), "vanilla anger");
        set(player, ENDERMAN, 45.0);
        helper.assertTrue(ForgeHooks.shouldSuppressEnderManAnger(enderman, player, ItemStack.EMPTY), "authorised");
        // The chest, a point beside the head and the back of the head are no eye contact.
        lookAt(player, enderman.getEyePosition().add(0.0, -0.8, 0.0));
        ticks(player, 40);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "chest");
        lookAt(player, enderman.getEyePosition().add(0.9, 0.0, 0.0));
        ticks(player, 40);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "beside");
        lookAt(player, enderman.getEyePosition());
        enderman.setYHeadRot(180.0F);
        ticks(player, 40);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "back of the head");
        enderman.setYHeadRot(0.0F);
        ticks(player, 8);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "a short glance");
        ticks(player, 20);
        helper.assertTrue(player.containerMenu instanceof TradeMenu menu && menu.isEyeContact(), "trade");
        helper.assertTrue(Attention.isHeld(enderman), "stays");
        player.closeContainer();
        ticks(player, 60);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "does not open again at once");
        lookAt(player, player.getEyePosition().add(0.0, 0.0, 5.0));
        ticks(player, 24);
        lookAt(player, enderman.getEyePosition());
        ticks(player, 28);
        helper.assertTrue(player.containerMenu instanceof TradeMenu, "opens again after looking away");
        player.closeContainer();
        // Only this look is tolerated: distance, attacks and lost reputation bring the vanilla behaviour back.
        player.teleportTo(enderman.getX(), enderman.getY(), enderman.getZ() + 20.0);
        helper.assertFalse(ForgeHooks.shouldSuppressEnderManAnger(enderman, player, ItemStack.EMPTY), "far away");
        player.teleportTo(enderman.getX(), enderman.getY(), enderman.getZ() + 3.0);
        enderman.hurt(player.damageSources().playerAttack(player), 1.0F);
        enderman.setTarget(null);
        helper.assertFalse(ForgeHooks.shouldSuppressEnderManAnger(enderman, player, ItemStack.EMPTY), "attacked");
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void wallsBlockEyeContact(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        set(player, ENDERMAN, 60.0);
        EnderMan enderman = enderman(helper, BuiltinContent.BUILDER);
        player.teleportTo(enderman.getX(), enderman.getY(), enderman.getZ() + 2.0);
        lookAt(player, enderman.getEyePosition());
        helper.assertTrue(EyeContact.findEyes(player) == enderman, "free view");
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
        helper.assertTrue(EyeContact.findEyes(player) == null, "pumpkin");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        for (int y = 2; y < 6; y++) {
            helper.setBlock(new BlockPos(2, y, 3), Blocks.STONE);
        }
        helper.assertTrue(EyeContact.findEyes(player) == null, "wall");
        end(helper, player);
    }

    // ---- quests ----------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void questFilesAreCompleteAndReachable(GameTestHelper helper) {
        helper.assertTrue(QuestManager.all().size() == 24, "quests: " + QuestManager.all().size());
        for (Quest quest : QuestManager.all()) {
            quest.requires().forEach(id -> helper.assertTrue(QuestManager.get(id) != null, "requires unknown " + id));
        }
        // Even an enemy finds a way back with every Elder.
        for (Civilization civilization : List.of(PIGLIN, ENDERMAN)) {
            helper.assertTrue(QuestManager.all().stream().filter(quest -> quest.civilization().equals(civilization.id())
                    && quest.repeatable() && quest.requiredReputation() == 0).count() >= 2, "way back for " + civilization.id());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deliveryQuestFromAcceptingToReward(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        EndermanElder elder = elder(helper);
        ResourceLocation id = offered(helper, player, elder, "enderman/pearls");
        helper.assertFalse(QuestService.complete(player, elder, id), "not accepted yet");
        DialogueService.chooseQuest(player, elder.getId(), id, "accept");
        helper.assertTrue(state(player, id) == QuestView.State.ACTIVE, "active");
        player.getInventory().add(new ItemStack(Items.ENDER_PEARL, 7));
        ItemStack named = new ItemStack(Items.ENDER_PEARL, 5);
        named.setHoverName(Component.literal("Mine"));
        player.getInventory().add(named);
        helper.assertTrue(QuestService.view(player, QuestManager.get(id)).goals().get(0).progress() == 7, "special items do not count");
        DialogueService.chooseQuest(player, elder.getId(), id, "complete");
        helper.assertTrue(state(player, id) == QuestView.State.ACTIVE, "incomplete");
        player.getInventory().add(new ItemStack(Items.ENDER_PEARL, 3));
        DialogueService.chooseQuest(player, elder.getId(), id, "complete");
        helper.assertTrue(player.getInventory().countItem(Items.ENDER_PEARL) == 7, "8 of 10 taken, the named ones stay");
        helper.assertTrue(player.getInventory().countItem(Items.END_ROD) == 4 && player.totalExperience == 40, "reward");
        near(helper, Reputation.get(player, ENDERMAN), 26.0, "reputation");
        helper.assertTrue(state(player, id) == QuestView.State.WAITING, "cooldown of a repeatable quest");
        helper.assertTrue(Citizen.get(elder).remembers(player.getUUID(), Memory.COMPLETED_QUEST), "remembered");
        PlayerRecord saved = CivilizationData.load(CivilizationData.get(player.server).save(new CompoundTag())).record(player.getUUID());
        helper.assertTrue(saved.quests().get(id).completions == 1, "saved");
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void countingQuestsCountDifferentThingsOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        EndermanElder elder = elder(helper);
        ResourceLocation flowers = offered(helper, player, elder, "enderman/flowers");
        QuestService.accept(player, elder, flowers);
        for (int i = 0; i < 4; i++) {
            BlockPos pos = helper.absolutePos(new BlockPos(i, 2, 0));
            helper.getLevel().setBlockAndUpdate(pos, Blocks.CHORUS_FLOWER.defaultBlockState());
            click(player, pos);
            click(player, pos);
            helper.assertTrue(CivilizationData.of(player).quest(flowers).get(0) == i + 1, "flower " + i);
        }
        helper.assertTrue(state(player, flowers) == QuestView.State.READY, "ready");
        QuestService.complete(player, elder, flowers);
        helper.assertTrue(QuestService.board(player, Citizen.get(elder)).stream().noneMatch(view -> view.id().equals(flowers)),
                "a unique quest is never offered again");
        ResourceLocation vermin = offered(helper, player, elder, "enderman/vermin");
        QuestService.accept(player, elder, vermin);
        for (int i = 0; i < 3; i++) {
            Endermite mite = helper.spawn(EntityType.ENDERMITE, 2, 2, 2);
            mite.hurt(player.damageSources().playerAttack(player), 1000.0F);
        }
        helper.assertTrue(state(player, vermin) == QuestView.State.READY, "kills");
        ResourceLocation voices = offered(helper, player, elder, "enderman/two_elders");
        QuestService.accept(player, elder, voices);
        EndermanElder second = elder(helper);
        DialogueService.open(player, elder);
        DialogueService.open(player, elder);
        helper.assertTrue(state(player, voices) == QuestView.State.ACTIVE, "the same Elder counts once");
        DialogueService.open(player, second);
        helper.assertTrue(state(player, voices) == QuestView.State.READY, "two Elders");
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void questsRespectReputationRequirementsAndLimits(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        EndermanElder elder = elder(helper);
        ResourceLocation breath = offered(helper, player, elder, "enderman/breath");
        helper.assertTrue(state(player, breath) == QuestView.State.LOCKED && !QuestService.accept(player, elder, breath), "locked");
        set(player, ENDERMAN, 60.0);
        for (long seed = 0; seed < 400; seed++) {
            Citizen.get(elder).identify(BuiltinContent.ENDER_ELDER, Gender.MALE, "Test", seed, false);
            helper.assertTrue(QuestService.board(player, Citizen.get(elder)).stream()
                    .noneMatch(view -> view.id().getPath().equals("enderman/far_cities")), "needs an earlier quest");
        }
        for (String name : List.of("pearls", "chorus", "relic")) {
            helper.assertTrue(QuestService.accept(player, elder, offered(helper, player, elder, "enderman/" + name)), name);
        }
        helper.assertFalse(QuestService.accept(player, elder, offered(helper, player, elder, "enderman/two_elders")), "limit");
        DialogueService.chooseQuest(player, elder.getId(), Civilizations.id("enderman/relic"), "abandon");
        helper.assertTrue(QuestService.accept(player, elder, offered(helper, player, elder, "enderman/two_elders")), "room again");
        Piglin stranger = piglin(helper, BuiltinContent.PIGLIN_ELDER, Gender.MALE);
        player.getInventory().add(new ItemStack(Items.ENDER_PEARL, 8));
        helper.assertFalse(QuestService.complete(player, stranger, Civilizations.id("enderman/pearls")), "wrong civilization");
        end(helper, player);
    }

    // ---- Enderman Elder --------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void elderIsStrongRareAndLeavesBlocksAlone(GameTestHelper helper) {
        EndermanElder elder = elder(helper);
        helper.assertTrue(elder.getMaxHealth() == 80.0F && elder.getBbHeight() > 3.3F, "stats");
        helper.assertTrue(elder.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getPriority() >= 10), "no block goals");
        helper.assertTrue(!elder.goalSelector.getAvailableGoals().isEmpty() && Citizen.get(elder).is(BuiltinContent.ENDER_ELDER), "AI, identity");
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var spawns = biomes.getOrThrow(Biomes.END_HIGHLANDS).getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
        helper.assertTrue(spawns.stream().anyMatch(spawn -> spawn.type == ModRegistry.ENDERMAN_ELDER.get()), "spawns in the End");
        helper.assertTrue(biomes.getOrThrow(Biomes.PLAINS).getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream()
                .noneMatch(spawn -> spawn.type == ModRegistry.ENDERMAN_ELDER.get()), "not in the overworld");
        int accepted = 0;
        for (int i = 0; i < 200; i++) {
            if (EndermanElder.canSpawn(ModRegistry.ENDERMAN_ELDER.get(), helper.getLevel(), MobSpawnType.NATURAL,
                    helper.absolutePos(new BlockPos(2, 2, 2)), helper.getLevel().random)) {
                accepted++;
            }
        }
        helper.assertTrue(accepted == 0, "never a second one nearby");
        helper.succeed();
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "test-player"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(new Vec3(2.5, 2.0, 2.5));
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, 0.0F, 0.0F);
        for (int i = 0; i < 65; i++) {
            player.tick(); // protection of new players
        }
        return player;
    }

    private static void ticks(ServerPlayer player, int count) {
        for (int i = 0; i < count; i++) {
            player.tickCount++;
            ForgeEventFactory.onPlayerPreTick(player);
            ForgeEventFactory.onPlayerPostTick(player);
        }
    }

    private static Piglin piglin(GameTestHelper helper, Profession profession, Gender gender) {
        Piglin piglin = helper.spawn(EntityType.PIGLIN, 2, 2, 1);
        piglin.setBaby(false);
        piglin.setImmuneToZombification(true);
        CitizenEvents.assign(piglin, profession, gender, false);
        return piglin;
    }

    private static EnderMan enderman(GameTestHelper helper, Profession profession) {
        EnderMan enderman = helper.spawn(EntityType.ENDERMAN, 2, 2, 1);
        CitizenEvents.assign(enderman, profession, Gender.FEMALE, false);
        enderman.setNoAi(true);
        enderman.setYRot(0.0F);
        enderman.setYHeadRot(0.0F);
        return enderman;
    }

    private static EndermanElder elder(GameTestHelper helper) {
        EndermanElder elder = helper.spawn(ModRegistry.ENDERMAN_ELDER.get(), 2, 2, 3);
        elder.setNoAi(true);
        return elder;
    }

    /** Gives the Elder a personality that offers the quest. */
    private static ResourceLocation offered(GameTestHelper helper, ServerPlayer player, EndermanElder elder, String quest) {
        ResourceLocation id = Civilizations.id(quest);
        for (long seed = 0; seed < 2000; seed++) {
            Citizen.get(elder).identify(BuiltinContent.ENDER_ELDER, seed % 2 == 0 ? Gender.MALE : Gender.FEMALE, "Test", seed, false);
            if (QuestService.board(player, Citizen.get(elder)).stream().anyMatch(view -> view.id().equals(id))) {
                return id;
            }
        }
        helper.fail("No Elder offers " + quest);
        return id;
    }

    private static QuestView.State state(ServerPlayer player, ResourceLocation id) {
        return QuestService.view(player, QuestManager.get(id)).state();
    }

    private static void click(ServerPlayer player, BlockPos pos) {
        ForgeHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void lookAt(ServerPlayer player, Vec3 point) {
        player.lookAt(EntityAnchorArgument.Anchor.EYES, point);
    }

    private static void set(ServerPlayer player, Civilization civilization, double value) {
        CivilizationData.get(player.server).setReputation(player.getUUID(), civilization, value);
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01, what + ": " + actual + " instead of " + expected);
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    // ---- voices ----------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void endermenSpeakWithTheirOwnVoices(GameTestHelper helper) {
        EnderMan enderman = helper.spawn(EntityType.ENDERMAN, 2, 2, 2);
        Set<String> heard = new HashSet<>();
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent.AtPosition> ear = event -> {
            if (event.getLevel() == helper.getLevel() && event.getPosition().distanceTo(enderman.position()) < 0.01 && event.getSound() != null
                    && event.getSound().value() != net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT) {
                heard.add(event.getSound().value().getLocation().getPath());
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, false,
                net.minecraftforge.event.PlayLevelSoundEvent.AtPosition.class, ear);
        try {
            CitizenEvents.assign(enderman, BuiltinContent.WANDERER, Gender.FEMALE, false);
            enderman.playAmbientSound();
            CitizenEvents.assign(enderman, BuiltinContent.WANDERER, Gender.MALE, false);
            enderman.playAmbientSound();
            CitizenEvents.assign(enderman, BuiltinContent.SENTINEL, Gender.FEMALE, false);
            enderman.playAmbientSound();
            EnderVoices.greet(enderman);
            CitizenEvents.assign(enderman, BuiltinContent.ENDER_ELDER, Gender.MALE, false);
            enderman.hurt(enderman.damageSources().generic(), 1.0F);
            enderman.invulnerableTime = 0;
            enderman.hurt(enderman.damageSources().genericKill(), 1000.0F);
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(ear);
        }
        helper.assertTrue(heard.equals(Set.of("enderman.woman.idle", "enderman.man.idle", "enderman.wise_woman.idle", "enderman.wise_woman.greet",
                "enderman.wise_man.hurt", "enderman.wise_man.death")), "heard " + heard);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyAnswerInAConversationIsSpoken(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        set(player, ENDERMAN, 50.0);
        EnderMan enderman = helper.spawn(EntityType.ENDERMAN, 2, 2, 2);
        CitizenEvents.assign(enderman, BuiltinContent.WANDERER, Gender.FEMALE, false);
        List<String> heard = new java.util.ArrayList<>();
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent.AtPosition> ear = event -> {
            if (event.getLevel() == helper.getLevel() && event.getPosition().distanceTo(enderman.position()) < 0.01 && event.getSound() != null
                    && event.getSound().value() != net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT) {
                heard.add(event.getSound().value().getLocation().getPath());
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, false,
                net.minecraftforge.event.PlayLevelSoundEvent.AtPosition.class, ear);
        try {
            DialogueService.open(player, enderman);
            DialogueService.choose(player, enderman.getId(), "chat");
            DialogueService.choose(player, enderman.getId(), "chat");
            DialogueService.choose(player, enderman.getId(), "close");
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(ear);
        }
        helper.assertTrue(heard.equals(List.of("enderman.woman.greet", "enderman.woman.idle", "enderman.woman.idle")), "heard " + heard);
        end(helper, player);
    }
}
