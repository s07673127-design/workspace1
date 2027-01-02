package com.mcatogether.gametest;

import com.mcatogether.Act;
import com.mcatogether.Config;
import com.mcatogether.Errand;
import com.mcatogether.Everyday;
import com.mcatogether.Family;
import com.mcatogether.Litter;
import com.mcatogether.Mca;
import com.mcatogether.McaTogether;
import com.mcatogether.OutfitItem;
import com.mcatogether.Outfits;
import com.mcatogether.Gas;
import com.mcatogether.Remarks;
import com.mcatogether.Scene;
import com.mcatogether.Scenes;
import com.mcatogether.Shop;
import com.mcatogether.Stream;
import com.mcatogether.Toilet;
import com.mcatogether.Trips;
import com.mojang.authlib.GameProfile;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.VillagerFactory;
import forge.net.conczin.mca.entity.ai.relationship.Gender;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(McaTogether.ID)
@PrefixGameTestTemplate(false)
public final class TogetherGameTests {
    private static final String ARENA = "arena";

    private TogetherGameTests() {
    }

    static void room(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 16, 8, 16)) {
            boolean edge = pos.getX() == 0 || pos.getX() == 16 || pos.getZ() == 0 || pos.getZ() == 16;
            helper.setBlock(pos, pos.getY() == 1 ? Blocks.DIRT : edge ? Blocks.STONE
                    : pos.getY() == 8 ? Blocks.GLASS : Blocks.AIR); // a roof: the rooms lie below underground lakes
        }
        helper.getLevel().setDayTime(6000);
        // No monsters from the dark corners: they hit people in the longer tests.
        helper.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, helper.getLevel().getServer());
        // Nobody goes away for lunch in the middle of a test.
        Config.MEALS.set(false);
        Config.TOILET.set(false);
    }

    static ServerPlayer player(GameTestHelper helper, double x, double z) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-player"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(new Vec3(x, 2, z));
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, 0, 0);
        player.setOnGround(true);
        return player;
    }

    static VillagerEntityMCA npc(GameTestHelper helper, double x, double z, VillagerProfession job) {
        Vec3 spot = helper.absoluteVec(new Vec3(x, 2, z));
        VillagerEntityMCA npc = VillagerFactory.newVillager(helper.getLevel()).withGender(Gender.FEMALE).withAge(0).withProfession(job, 2)
                .withPosition(spot).spawn(MobSpawnType.COMMAND);
        npc.setPersistenceRequired();
        return npc;
    }

    static void done(GameTestHelper helper, ServerPlayer player) {
        Scenes.stop(player);
        player.connection.disconnect(net.minecraft.network.chat.Component.literal("done"));
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    /** With an NPC that is a friend, but not the partner. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void onlyPartnersGetClose(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        Mca.reward(npc, player, 100);
        for (Act act : Act.values()) {
            if (act.who == Act.Who.PARTNER || act == Act.EAT) {
                Scenes.ask(player, npc.getId(), act, 0);
                helper.assertTrue(Scenes.of(npc) == null, act + " must not work with a friend");
            }
        }
        done(helper, player);
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void strangersRefuse(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        int hearts = Mca.hearts(npc, player);
        Mca.reward(npc, player, -hearts);
        Scenes.ask(player, npc.getId(), Act.STARGAZE, 0);
        helper.assertTrue(Scenes.of(npc) == null, "a stranger does not lie down next to somebody");
        Scenes.ask(player, npc.getId(), Act.ROCK_PAPER_SCISSORS, 1);
        helper.assertTrue(Scenes.of(npc) != null, "but they play");
        done(helper, player);
    }

    private static void plays(GameTestHelper helper, Act act, ItemStack hand, boolean married) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, hand);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        Mca.reward(npc, player, 60);
        if (married) {
            npc.getRelationships().marry(player);
            helper.assertTrue(Mca.isPartner(npc, player), "married");
        }
        int hearts = Mca.hearts(npc, player);
        float health = npc.getHealth();
        helper.runAfterDelay(5, () -> {
            player.setOnGround(true);
            Scenes.ask(player, npc.getId(), act, 1);
            Scene scene = Scenes.of(npc);
            helper.assertTrue(scene != null && Scenes.of(player) == scene, act + " did not begin");
        });
        helper.runAfterDelay(30, () -> helper.assertTrue(Scenes.of(npc) != null, act + " broke off"));
        helper.runAfterDelay(act.ticks + 12, () -> {
            helper.assertTrue(Scenes.of(npc) == null && Scenes.of(player) == null, act + " did not end");
            helper.assertTrue(npc.getMainHandItem().isEmpty(), act + ": the NPC keeps " + npc.getMainHandItem());
            helper.assertTrue(Mca.hearts(npc, player) > hearts, act + " gave no hearts");
            helper.assertTrue(npc.getHealth() >= health, act + " hurt the NPC");
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void picnicTakesTheBlanketAway(GameTestHelper helper) {
        plays(helper, Act.PICNIC, ItemStack.EMPTY, true);
        helper.runAfterDelay(30, () -> helper.assertTrue(carpets(helper) > 3, "no blanket"));
        helper.runAfterDelay(Act.PICNIC.ticks + 8, () -> helper.assertTrue(carpets(helper) == 0, "the blanket stays"));
    }

    private static int carpets(GameTestHelper helper) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 1, 15, 3, 15)) {
            count += helper.getBlockState(pos).is(Blocks.RED_CARPET) ? 1 : 0;
        }
        return count;
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void campfireAndUmbrellaNeedFireAndRain(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        npc.getRelationships().marry(player);
        Scenes.ask(player, npc.getId(), Act.UMBRELLA, 0);
        helper.assertTrue(Scenes.of(npc) == null, "an umbrella without rain");
        Scenes.ask(player, npc.getId(), Act.CAMPFIRE, 0);
        helper.assertTrue(Scenes.of(npc) == null, "a campfire without a fire");
        helper.setBlock(new BlockPos(5, 2, 7), Blocks.CAMPFIRE);
        helper.runAfterDelay(5, () -> {
            player.setOnGround(true);
            Scenes.ask(player, npc.getId(), Act.CAMPFIRE, 0);
            helper.assertTrue(Scenes.of(npc) != null, "did not sit down at the fire");
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(Scenes.of(npc) != null, "got up again");
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 450)
    public static void dinner(GameTestHelper helper) {
        plays(helper, Act.DINNER, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 450)
    public static void feedCake(GameTestHelper helper) {
        plays(helper, Act.FEED_CAKE, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 450)
    public static void loveLetter(GameTestHelper helper) {
        plays(helper, Act.LOVE_LETTER, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void fixHair(GameTestHelper helper) {
        plays(helper, Act.FIX_HAIR, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void hug(GameTestHelper helper) {
        plays(helper, Act.HUG, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void handKiss(GameTestHelper helper) {
        plays(helper, Act.HAND_KISS, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void flowers(GameTestHelper helper) {
        plays(helper, Act.FLOWERS, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void serenade(GameTestHelper helper) {
        plays(helper, Act.SERENADE, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void twirl(GameTestHelper helper) {
        plays(helper, Act.TWIRL, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void heartHands(GameTestHelper helper) {
        plays(helper, Act.HEART_HANDS, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void sweetWords(GameTestHelper helper) {
        plays(helper, Act.SWEET_WORDS, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void rateOutfit(GameTestHelper helper) {
        plays(helper, Act.RATE_OUTFIT, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void highFive(GameTestHelper helper) {
        plays(helper, Act.HIGH_FIVE, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void fistBump(GameTestHelper helper) {
        plays(helper, Act.FIST_BUMP, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void joke(GameTestHelper helper) {
        plays(helper, Act.JOKE, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void handshake(GameTestHelper helper) {
        plays(helper, Act.HANDSHAKE, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void armInArm(GameTestHelper helper) {
        plays(helper, Act.ARM_IN_ARM, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void haggleGivesBetterPrices(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA nobody = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        VillagerEntityMCA trader = npc(helper, 7.5, 7.5, VillagerProfession.FARMER);
        Scenes.ask(player, nobody.getId(), Act.HAGGLE, 0);
        helper.assertTrue(Scenes.of(nobody) == null, "somebody without a shop cannot haggle");
        helper.runAfterDelay(5, () -> {
            player.setOnGround(true);
            Scenes.ask(player, trader.getId(), Act.HAGGLE, 0);
            helper.assertTrue(Scenes.of(trader) != null, "haggling did not begin");
        });
        helper.runAfterDelay(Act.HAGGLE.ticks + 12, () -> {
            helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.HERO_OF_THE_VILLAGE), "no better prices");
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void neighbourNeedsBedNearby(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        Scenes.ask(player, npc.getId(), Act.NEIGHBOUR, 0);
        helper.assertTrue(Scenes.of(npc) == null, "nobody is a neighbour without a bed");
        player.setRespawnPosition(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(3, 2, 3)), 0, true, false);
        helper.runAfterDelay(5, () -> {
            player.setOnGround(true);
            Scenes.ask(player, npc.getId(), Act.NEIGHBOUR, 0);
            helper.assertTrue(Scenes.of(npc) != null, "the chat did not begin");
        });
        helper.runAfterDelay(Act.NEIGHBOUR.ticks + 12, () -> {
            helper.assertTrue(!player.getInventory().isEmpty(), "no present");
            done(helper, player);
        });
    }

    /** Sent by the player: goes to dry ground near the water, and the bar is empty afterwards. */
    @GameTest(template = ARENA, timeoutTicks = 700)
    public static void goesNearWaterNotIntoIt(GameTestHelper helper) {
        room(helper);
        for (BlockPos pos : BlockPos.betweenClosed(10, 1, 6, 13, 1, 10)) {
            helper.setBlock(pos, Blocks.WATER);
        }
        ServerPlayer player = player(helper, 3.5, 3.5);
        VillagerEntityMCA npc = npc(helper, 3.5, 6.5, VillagerProfession.NONE);
        helper.runAfterDelay(5, () -> {
            helper.getLevel().setDayTime(Everyday.when(npc, Act.PEE, false) + 10);
            helper.assertTrue(Everyday.need(npc, Act.PEE) == 100, "urgent at the usual time");
            Scenes.ask(player, npc.getId(), Act.PEE, 0);
            helper.assertTrue(Everyday.need(npc, Act.PEE) == 0, "done: nothing is urgent any more");
        });
        helper.succeedWhen(() -> {
            Scene scene = Scenes.of(npc);
            helper.assertTrue(scene != null, "has not begun");
            BlockPos at = npc.blockPosition();
            helper.assertTrue(!npc.isInWater() && helper.getLevel().getFluidState(at).isEmpty() && helper.getLevel().getFluidState(at.below()).isEmpty(), "stands in the water");
            helper.assertTrue(Errand.isAtWater(helper.getLevel(), at), "not one block away from the water");
            Scenes.end(scene, false);
            player.connection.disconnect(net.minecraft.network.chat.Component.literal("done"));
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    private static Scene begun(GameTestHelper helper, VillagerEntityMCA npc) {
        Scene scene = Scenes.of(npc);
        helper.assertTrue(scene != null && scene.age > 12, "has not begun");
        BlockPos at = npc.blockPosition();
        helper.assertTrue(Math.abs(npc.getY() - Errand.ground(helper.getLevel(), at).y) < 0.01, "floats at " + npc.getY());
        return scene;
    }

    /** The nearest water is walled in; there is other water further away, and high grass on its shore. */
    @GameTest(template = ARENA, timeoutTicks = 700)
    public static void leavesOutWaterBehindAWall(GameTestHelper helper) {
        room(helper);
        for (BlockPos pos : BlockPos.betweenClosed(4, 2, 1, 4, 5, 15)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 6, 1, 1, 9)) {
            helper.setBlock(pos, Blocks.WATER);
        }
        for (BlockPos pos : BlockPos.betweenClosed(13, 1, 6, 15, 1, 10)) {
            helper.setBlock(pos, Blocks.WATER);
        }
        for (BlockPos pos : BlockPos.betweenClosed(6, 2, 1, 12, 2, 15)) {
            helper.setBlock(pos.below(), Blocks.GRASS_BLOCK);
            helper.setBlock(pos, Blocks.GRASS);
        }
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.PEE));
        helper.succeedWhen(() -> {
            Scene scene = begun(helper, npc);
            BlockPos at = npc.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO));
            helper.assertTrue(at.getX() > 4 && Errand.isAtWater(helper.getLevel(), npc.blockPosition()), "not at the other water: " + at);
            Scenes.end(scene, false);
        });
    }

    /** Out of a house with a closed door, over a step and around a fence. */
    @GameTest(template = ARENA, timeoutTicks = 900)
    public static void opensDoorsAndPassesObstacles(GameTestHelper helper) {
        room(helper);
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 6, 15, 4, 6)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        BlockPos door = new BlockPos(4, 2, 6);
        helper.setBlock(door, Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.SOUTH));
        helper.setBlock(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (BlockPos pos : BlockPos.betweenClosed(1, 2, 9, 11, 2, 9)) {
            helper.setBlock(pos, Blocks.OAK_FENCE);
        }
        for (BlockPos pos : BlockPos.betweenClosed(12, 2, 9, 15, 2, 9)) {
            helper.setBlock(pos, Blocks.DIRT);
        }
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 13, 5, 1, 15)) {
            helper.setBlock(pos, Blocks.WATER);
        }
        VillagerEntityMCA npc = npc(helper, 8.5, 3.5, VillagerProfession.NONE);
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.POOP));
        helper.succeedWhen(() -> {
            Scene scene = begun(helper, npc);
            BlockPos at = npc.blockPosition().subtract(helper.absolutePos(BlockPos.ZERO));
            helper.assertTrue(at.getZ() > 9 && Errand.isAtWater(helper.getLevel(), npc.blockPosition()), "still on the wrong side: " + at);
            helper.assertBlockProperty(door, net.minecraft.world.level.block.DoorBlock.OPEN, false);
            Scenes.end(scene, false);
        });
    }

    /** Without a toilet and without water they hold it, and it stays urgent. */
    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void holdsItWithoutWater(GameTestHelper helper) {
        room(helper);
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 16, 9, 16)) {
            if (pos.getX() == 0 || pos.getX() == 16 || pos.getZ() == 0 || pos.getZ() == 16) {
                helper.setBlock(pos, Blocks.STONE); // nobody gets out to the water of the others
            }
        }
        VillagerEntityMCA npc = npc(helper, 8.5, 8.5, VillagerProfession.NONE);
        helper.getLevel().setDayTime(Everyday.when(npc, Act.POOP, false) + 10);
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.POOP));
        helper.onEachTick(() -> helper.assertTrue(Scenes.of(npc) == null, "went although there is no water"));
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(!Everyday.today(npc, Act.POOP), "counts as done");
            helper.succeed();
        });
    }

    /** The fuller, the more often; and it can be heard, seen and smelled without anything going wrong. */
    @GameTest(template = ARENA, batch = "gas", timeoutTicks = 200)
    public static void windComesMoreOftenWhenFull(GameTestHelper helper) {
        room(helper);
        helper.assertTrue(Gas.seconds(10) == 0 && Gas.seconds(40) > Gas.seconds(70) && Gas.seconds(70) > Gas.seconds(100) && Gas.seconds(100) == 30, "how often");
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 7.5, 7.5, VillagerProfession.NONE);
        VillagerEntityMCA other = npc(helper, 9.5, 7.5, VillagerProfession.NONE);
        java.util.List<String> said = new java.util.ArrayList<>();
        Gas.SAID = said::add;
        helper.runAfterDelay(10, () -> Gas.let(npc));
        helper.runAfterDelay(80, () -> {
            Gas.SAID = null;
            helper.assertTrue(said.size() == 2 && said.get(0).matches("fart\\.(sorry|excuse)\\.[1-4]") && said.get(1).matches("fart\\.near\\.[1-4]"), "said " + said);
            other.discard();
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, batch = "gas2", timeoutTicks = 200)
    public static void reactsToThePlayer(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        helper.assertTrue(!Remarks.happened(player, "hello"), "nobody is there");
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        helper.runAfterDelay(5, () -> {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(Remarks.small(npc, player).equals(java.util.List.of("weapon")), "sees " + Remarks.small(npc, player));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.POPPY));
            helper.assertTrue(Remarks.small(npc, player).equals(java.util.List.of("flower")), "sees " + Remarks.small(npc, player));
            helper.assertTrue(Remarks.happened(player, "hello"), "no answer");
            helper.assertTrue(!Remarks.happened(player, "hello"), "answers again at once");
            player.setHealth(5);
            helper.assertTrue("hurt".equals(Remarks.about(npc, player)), "does not see the wounds");
            done(helper, player);
        });
    }

    /** On the edge with both feet on the ground, looking away from the toilet; afterwards they stand before it. */
    @GameTest(template = ARENA, timeoutTicks = 700)
    public static void sitsOnTheToilet(GameTestHelper helper) {
        room(helper);
        BlockPos toilet = new BlockPos(10, 2, 8);
        helper.setBlock(toilet, Blocks.SMOOTH_STONE_SLAB);
        VillagerEntityMCA npc = npc(helper, 4.5, 8.5, VillagerProfession.NONE);
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.POOP));
        helper.succeedWhen(() -> {
            Scene scene = Scenes.of(npc);
            helper.assertTrue(scene != null && scene.age > 12, "has not begun");
            helper.assertTrue(Toilet.how(scene.detail) == Toilet.ON_TOILET, "not on the toilet");
            Vec3 way = npc.position().subtract(helper.absoluteVec(new Vec3(10.5, 2, 8.5)));
            helper.assertTrue(way.horizontalDistance() < 0.35 && Math.abs(way.y) < 0.01, "not there: " + way);
            helper.assertTrue(way.normalize().dot(Vec3.directionFromRotation(0, scene.npcYaw)) > 0.99, "looks the wrong way");
            Scenes.end(scene, false);
            helper.assertTrue(helper.getLevel().noCollision(npc), "stuck in the toilet");
        });
    }

    /** Never the same pose twice in a row, and each of them exists. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void posesChange(GameTestHelper helper) {
        room(helper);
        VillagerEntityMCA npc = npc(helper, 8.5, 8.5, VillagerProfession.NONE);
        for (Act act : new Act[]{Act.PEE, Act.POOP}) {
            for (int how = 0; how < 3; how++) {
                int last = -1;
                java.util.Set<Integer> seen = new java.util.HashSet<>();
                for (int i = 0; i < 200; i++) {
                    int next = Toilet.detail(npc, act, how);
                    helper.assertTrue(next != last && Toilet.how(next) == how && Toilet.pose(next) < Toilet.POSES[how], "wrong: " + next);
                    seen.add(last = next);
                }
                helper.assertTrue(seen.size() == 4, "only " + seen);
            }
        }
        for (int length : new int[]{100, 600, 2400}) {
            helper.assertTrue(Stream.strength(0, length) == 0 && Stream.strength(length, length) == 0 && Stream.strength(length / 2F, length) > 0.8F, "stream at " + length);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void lift(GameTestHelper helper) {
        plays(helper, Act.LIFT, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 500)
    public static void slowDance(GameTestHelper helper) {
        plays(helper, Act.SLOW_DANCE, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 250)
    public static void massage(GameTestHelper helper) {
        plays(helper, Act.MASSAGE, ItemStack.EMPTY, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void rockPaperScissors(GameTestHelper helper) {
        plays(helper, Act.ROCK_PAPER_SCISSORS, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void toast(GameTestHelper helper) {
        plays(helper, Act.TOAST, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 250)
    public static void meal(GameTestHelper helper) {
        plays(helper, Act.MEAL, new ItemStack(Items.BREAD, 3), false);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void pinkyPromise(GameTestHelper helper) {
        plays(helper, Act.PINKY_PROMISE, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 700)
    public static void snowballFight(GameTestHelper helper) {
        plays(helper, Act.SNOWBALLS, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 1100)
    public static void tagGame(GameTestHelper helper) {
        plays(helper, Act.TAG, ItemStack.EMPTY, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void touchInTagIsNoBlow(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 7, VillagerProfession.NONE);
        Mca.reward(npc, player, 60);
        Scenes.ask(player, npc.getId(), Act.TAG, 0);
        float health = npc.getHealth();
        int hearts = Mca.hearts(npc, player);
        float own = player.getHealth();
        player.attack(npc);
        helper.assertTrue(npc.getHealth() == health && Mca.hearts(npc, player) == hearts, "a touch must not hurt");
        // Now the NPC has to catch the player, who stands still.
        helper.runAfterDelay(140, () -> {
            helper.assertTrue(Scenes.of(npc) != null, "the game goes on");
            helper.assertTrue(player.getHealth() >= own, "nor the player: " + player.getHealth() + " " + player.getLastDamageSource());
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void snowballOfFriendDoesNotHurt(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        Mca.reward(npc, player, 60);
        Scenes.ask(player, npc.getId(), Act.SNOWBALLS, 0);
        int hearts = Mca.hearts(npc, player);
        float health = npc.getHealth();
        Snowball ball = new Snowball(helper.getLevel(), player);
        ball.shoot(0, 0, 1, 1.5F, 0);
        helper.getLevel().addFreshEntity(ball);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(ball.isRemoved(), "the ball has hit");
            helper.assertTrue(npc.getHealth() >= health && Mca.hearts(npc, player) == hearts && npc.hurtTime == 0,
                    "hurt: " + npc.getHealth() + "/" + npc.getMaxHealth() + " hearts " + hearts + " -> " + Mca.hearts(npc, player) + " " + npc.hurtTime);
            helper.assertTrue(Scenes.of(npc) != null, "the fight goes on");
            done(helper, player);
        });
    }

    private static void endless(GameTestHelper helper, Act act, boolean married) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        Mca.reward(npc, player, 60);
        if (married) {
            npc.getRelationships().marry(player);
        }
        bed(helper, new BlockPos(7, 2, 5));
        bed(helper, new BlockPos(8, 2, 5));
        helper.runAfterDelay(5, () -> {
            player.setOnGround(true);
            Scenes.ask(player, npc.getId(), act, 0);
            helper.assertTrue(Scenes.of(npc) != null, act + " did not begin");
        });
        helper.runAfterDelay(260, () -> {
            helper.assertTrue(Scenes.of(npc) != null, act + " broke off");
            helper.assertTrue(npc.distanceTo(player) < 1.3, act + ": they are not together: " + npc.distanceTo(player));
            player.setShiftKeyDown(true);
        });
        helper.runAfterDelay(265, () -> {
            helper.assertTrue(Scenes.of(npc) == null, act + " must end when the player sneaks");
            done(helper, player);
        });
    }

    private static void bed(GameTestHelper helper, BlockPos foot) {
        var bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        helper.setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT));
        helper.setBlock(foot.south(), bed.setValue(BedBlock.PART, BedPart.HEAD));
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void stargaze(GameTestHelper helper) {
        endless(helper, Act.STARGAZE, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void backToBack(GameTestHelper helper) {
        endless(helper, Act.BACK_TO_BACK, false);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void shoulderRest(GameTestHelper helper) {
        endless(helper, Act.SHOULDER_REST, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void bedHands(GameTestHelper helper) {
        endless(helper, Act.BED_HANDS, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void bedShoulder(GameTestHelper helper) {
        endless(helper, Act.BED_SHOULDER, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void bedTalk(GameTestHelper helper) {
        endless(helper, Act.BED_TALK, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void bedBackHug(GameTestHelper helper) {
        endless(helper, Act.BED_BACK_HUG, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void bedCuddle(GameTestHelper helper) {
        endless(helper, Act.BED_CUDDLE, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void bedRead(GameTestHelper helper) {
        endless(helper, Act.BED_READ, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void findsAnotherBed(GameTestHelper helper) {
        room(helper);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        bed(helper, new BlockPos(7, 2, 5));
        var home = net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME;
        // Their old bed is gone.
        npc.getBrain().setMemory(home, net.minecraft.core.GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(new BlockPos(3, 2, 3))));
        helper.runAfterDelay(5, () -> {
            BlockPos bed = com.mcatogether.Beds.find(npc);
            helper.assertTrue(bed != null && helper.getLevel().getBlockState(bed).getBlock() instanceof BedBlock, "no bed: " + bed);
            helper.assertTrue(npc.getBrain().getMemory(home).orElseThrow().pos().equals(bed), "does not know the bed");
            helper.assertTrue(com.mcatogether.Beds.find(npc) == null, "changes a good bed");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void lieHug(GameTestHelper helper) {
        endless(helper, Act.LIE_HUG, true);
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void holdHandsFollowsThePlayer(GameTestHelper helper) {
        room(helper);
        // One step up on the way.
        for (int x = 1; x < 16; x++) {
            for (int z = 9; z < 16; z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.DIRT);
            }
        }
        ServerPlayer player = player(helper, 8.5, 2.5);
        VillagerEntityMCA npc = npc(helper, 8.5, 4.5, VillagerProfession.NONE);
        npc.getRelationships().marry(player);
        Scenes.ask(player, npc.getId(), Act.HOLD_HANDS, 0);
        helper.assertTrue(Scenes.of(npc) != null, "did not begin");
        for (int i = 1; i <= 100; i++) {
            double z = 2.5 + i * 0.1;
            helper.runAfterDelay(30 + i, () -> {
                Vec3 to = helper.absoluteVec(new Vec3(8.5, z > 8.7 ? 3 : 2, z));
                player.teleportTo(to.x, to.y, to.z);
            });
        }
        helper.runAfterDelay(140, () -> {
            helper.assertTrue(Scenes.of(npc) != null, "let go");
            double far = npc.distanceTo(player);
            helper.assertTrue(far > 0.6 && far < 1.2, "hand in hand, not " + far);
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void helpMakesCropsGrow(GameTestHelper helper) {
        room(helper);
        for (int x = 3; x < 9; x++) {
            helper.setBlock(new BlockPos(x, 1, 10), Blocks.FARMLAND);
            helper.setBlock(new BlockPos(x, 2, 12), Blocks.GLOWSTONE);
        }
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.FARMER);
        helper.runAfterDelay(30, () -> {
            for (int x = 3; x < 9; x++) {
                helper.setBlock(new BlockPos(x, 2, 10), Blocks.WHEAT);
            }
            Scenes.ask(player, npc.getId(), Act.HELP, 0);
            helper.assertTrue(Scenes.of(npc) != null, "did not begin");
        });
        helper.runAfterDelay(240, () -> {
            int grown = 0;
            for (int x = 3; x < 9; x++) {
                grown += helper.getBlockState(new BlockPos(x, 2, 10)).getOptionalValue(CropBlock.AGE).orElse(0);
            }
            helper.assertTrue(grown >= 6, "grown only " + grown + " " + helper.getBlockState(new BlockPos(4, 2, 10)));
            done(helper, player);
        });
    }

    /** What they hold for a scene is swapped back even if the game was stopped in the middle. */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void handIsSaved(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 7.5, VillagerProfession.NONE);
        npc.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
        Mca.reward(npc, player, 60);
        Scenes.ask(player, npc.getId(), Act.TOAST, 0);
        helper.assertTrue(npc.getMainHandItem().is(Items.HONEY_BOTTLE), "holds a bottle");
        var saved = new net.minecraft.nbt.CompoundTag();
        npc.saveWithoutId(saved);
        saved.putUUID("UUID", UUID.randomUUID());
        VillagerEntityMCA again = VillagerFactory.newVillager(helper.getLevel()).build();
        again.load(saved);
        helper.getLevel().addFreshEntity(again);
        helper.assertTrue(again.getMainHandItem().is(Items.COMPASS), "has the compass again, not " + again.getMainHandItem());
        done(helper, player);
    }

    private static void door(GameTestHelper helper, BlockPos at, boolean open) {
        var door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, open).setValue(DoorBlock.FACING, Direction.SOUTH);
        helper.setBlock(at, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(at.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void closesDoorBehind(GameTestHelper helper) {
        room(helper);
        BlockPos at = new BlockPos(8, 2, 8);
        BlockPos other = new BlockPos(12, 2, 12);
        door(helper, at, true);
        door(helper, other, true);
        VillagerEntityMCA npc = npc(helper, 8.5, 5.5, VillagerProfession.NONE);
        npc.setNoAi(true);
        for (int i = 1; i <= 60; i++) {
            double z = 5.5 + i * 0.1;
            helper.runAfterDelay(i, () -> {
                Vec3 to = helper.absoluteVec(new Vec3(8.5, 2, z));
                npc.setPos(to.x, to.y, to.z);
                if (Math.abs(z - 8.5) < 0.5) {
                    helper.assertTrue(helper.getBlockState(at).getValue(DoorBlock.OPEN), "closed in their face");
                }
            });
        }
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(!helper.getBlockState(at).getValue(DoorBlock.OPEN), "the door is still open");
            helper.assertTrue(helper.getBlockState(other).getValue(DoorBlock.OPEN), "a door that nobody used stays as it is");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void mealsAndToiletOncePerDay(GameTestHelper helper) {
        room(helper);
        for (int i = 0; i < 30; i++) {
            VillagerEntityMCA npc = npc(helper, 5.5, 5.5, VillagerProfession.NONE);
            int pee = Everyday.when(npc, Act.PEE, false);
            int poop = Everyday.when(npc, Act.POOP, false);
            helper.assertTrue(poop - pee >= 1500, "two different times: " + pee + " and " + poop);
            helper.assertTrue(pee > 0 && poop < 12000, "by day");
            npc.discard();
        }
        helper.succeed();
    }

    /** The whole thing: 30 seconds long. */
    @GameTest(template = ARENA, timeoutTicks = 1400)
    public static void toiletTakesThirtySeconds(GameTestHelper helper) {
        room(helper);
        VillagerEntityMCA npc = npc(helper, 8.5, 8.5, VillagerProfession.NONE);
        int[] seen = new int[2];
        for (BlockPos pos : BlockPos.betweenClosed(11, 1, 6, 13, 1, 10)) {
            helper.setBlock(pos, Blocks.WATER);
        }
        Everyday.begin(npc, Act.POOP);
        helper.onEachTick(() -> {
            Scene scene = Scenes.of(npc);
            if (scene != null) {
                seen[0]++;
            } else if (seen[0] > 0 && seen[1]++ == 0) {
                if (seen[0] >= 595 && seen[0] <= 603) {
                    helper.succeed();
                } else {
                    helper.fail("lasted " + seen[0] + " ticks");
                }
            }
        });
    }

    /** What is left disappears after its time, and only if it is still there. */
    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void litterVanishes(GameTestHelper helper) {
        room(helper);
        Litter litter = Litter.of(helper.getLevel());
        BlockPos first = new BlockPos(4, 2, 4);
        BlockPos second = new BlockPos(6, 2, 4);
        helper.setBlock(new BlockPos(9, 2, 4), Blocks.GOLD_BLOCK);
        helper.assertTrue(litter.put(helper.getLevel(), helper.absolutePos(first), Blocks.RED_CARPET.defaultBlockState(), 60), "put");
        helper.assertTrue(litter.put(helper.getLevel(), helper.absolutePos(second), Blocks.RED_CARPET.defaultBlockState(), 60), "put");
        helper.assertTrue(!litter.put(helper.getLevel(), helper.absolutePos(new BlockPos(9, 2, 4)), Blocks.RED_CARPET.defaultBlockState(), 60), "never replaces a block");
        helper.setBlock(second, Blocks.CHEST);
        helper.runAfterDelay(40, () -> helper.assertBlockPresent(Blocks.RED_CARPET, first));
        helper.runAfterDelay(90, () -> {
            helper.assertBlockPresent(Blocks.AIR, first);
            helper.assertBlockPresent(Blocks.CHEST, second);
            helper.assertBlockPresent(Blocks.GOLD_BLOCK, new BlockPos(9, 2, 4));
            helper.succeed();
        });
    }

    private static void wish(GameTestHelper helper, VillagerEntityMCA npc, ServerPlayer player) {
        Mca.reward(npc, player, 200);
        npc.getRelationships().marry(player);
        npc.getRelationships().startProcreating(helper.getLevel().getGameTime());
        helper.assertTrue(Scenes.of(npc) != null, "no hug");
    }

    private static int babies(ServerPlayer player) {
        return player.getInventory().items.stream().filter(stack -> stack.getItem() instanceof forge.net.conczin.mca.item.BabyItem).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = ARENA, batch = "baby", timeoutTicks = 900)
    public static void motherCarriesThenGivesTheBaby(GameTestHelper helper) {
        room(helper);
        Config.BABY_SECONDS.set(8);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 7.5, VillagerProfession.FARMER);
        helper.runAfterDelay(5, () -> wish(helper, npc, player));
        helper.runAfterDelay(230, () -> {
            helper.assertTrue(Family.isPregnant(npc) && babies(player) == 0, "not pregnant, or the baby is there at once");
            helper.assertTrue(Family.refuses(npc, player), "a second time at once");
            var data = npc.getPersistentData().getCompound("McaTogetherFamily");
            helper.assertTrue(data.getLong("Until") - data.getLong("Since") == 240000, "not ten days");
            data.putLong("Until", 0);
        });
        helper.runAfterDelay(350, () -> {
            helper.assertTrue(!Family.isPregnant(npc) && npc.getMainHandItem().getItem() instanceof forge.net.conczin.mca.item.BabyItem, "the mother does not hold it: " + npc.getMainHandItem());
            helper.assertTrue(babies(player) == 0, "given too early");
        });
        helper.runAfterDelay(351, () -> helper.succeedWhen(() -> {
            helper.assertTrue(babies(player) > 0, "not given to the player");
            helper.assertTrue(npc.getMainHandItem().isEmpty(), "the mother has it too");
            Config.BABY_SECONDS.set(60);
            done(helper, player);
        }));
    }

    @GameTest(template = ARENA, batch = "baby_man", timeoutTicks = 400)
    public static void twoMenAdopt(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 7.5, VillagerProfession.NONE);
        npc.getGenetics().setGender(Gender.MALE);
        boolean woman = Family.isWoman(player);
        helper.runAfterDelay(5, () -> wish(helper, npc, player));
        helper.runAfterDelay(230, () -> {
            helper.assertTrue(!Family.isPregnant(npc), "a man is pregnant");
            helper.assertTrue(woman ? Family.isPregnant(player) && babies(player) == 0 : babies(player) > 0, "no child for a player who is a " + (woman ? "woman" : "man"));
            done(helper, player);
        });
    }

    /** Nobody minds being seen: they go on whoever stands before them. */
    @GameTest(template = ARENA, timeoutTicks = 400)
    public static void goesOnWhenLookedAt(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 8.5, 4.5);
        for (BlockPos pos : BlockPos.betweenClosed(11, 1, 6, 13, 1, 10)) {
            helper.setBlock(pos, Blocks.WATER);
        }
        VillagerEntityMCA npc = npc(helper, 8.5, 7.5, VillagerProfession.NONE);
        helper.runAfterDelay(5, () -> Everyday.begin(npc, Act.POOP));
        int[] long_ = {0};
        helper.onEachTick(() -> {
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, npc.getEyePosition());
            if (Scenes.of(npc) != null && ++long_[0] == 150) {
                done(helper, player);
            }
        });
    }

    private static final String FARMER = "mca:skins/clothing/normal/female/farmer/0.png";

    private static void tryOn(GameTestHelper helper, boolean likes) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        npc.getRelationships().marry(player);
        npc.setClothes("mca:skins/clothing/normal/female/baker/0.png");
        int hearts = Mca.hearts(npc, player);
        helper.runAfterDelay(5, () -> {
            Config.LIKES.set(likes ? 100 : 0);
            player.setOnGround(true);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, OutfitItem.of(FARMER));
            player.interactOn(npc, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(Scenes.of(npc) != null && player.getMainHandItem().isEmpty(), "they do not take it");
            Config.LIKES.set(60);
        });
        helper.runAfterDelay(100, () -> helper.assertTrue(npc.getClothes().contains("baker") && npc.getMainHandItem().isEmpty(), "their own clothes stay on below"));
        helper.runAfterDelay(260, () -> {
            boolean back = player.getInventory().items.stream().anyMatch(stack -> !stack.isEmpty() && OutfitItem.clothes(stack).equals(FARMER));
            helper.assertTrue(Scenes.of(npc) == null && npc.getMainHandItem().isEmpty(), "not over");
            helper.assertTrue(npc.getClothes().contains(likes ? "farmer" : "baker") && back != likes, "wears " + npc.getClothes() + ", given back: " + back);
            helper.assertTrue(!likes || Mca.hearts(npc, player) > hearts && npc.isClothingLocked(), "no thanks");
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, batch = "outfit_like", timeoutTicks = 400)
    public static void keepsWhatTheyLike(GameTestHelper helper) {
        tryOn(helper, true);
    }

    @GameTest(template = ARENA, batch = "outfit_dislike", timeoutTicks = 400)
    public static void givesBackWhatTheyDislike(GameTestHelper helper) {
        tryOn(helper, false);
    }

    @GameTest(template = ARENA, batch = "outfit_broken", timeoutTicks = 200)
    public static void interruptedOutfitIsNotLost(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        npc.getRelationships().marry(player);
        helper.runAfterDelay(5, () -> {
            player.setOnGround(true);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, OutfitItem.of(FARMER));
            player.interactOn(npc, net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(Scenes.of(npc) != null, "not begun");
            Scenes.stop(player);
            helper.assertTrue(player.getInventory().items.stream().anyMatch(stack -> !stack.isEmpty() && OutfitItem.clothes(stack).equals(FARMER)), "lost");
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, batch = "shop_trip", timeoutTicks = 300)
    public static void togetherToTheShop(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 2.5, 2.5);
        VillagerEntityMCA npc = npc(helper, 2.5, 4.5, VillagerProfession.NONE);
        npc.getRelationships().marry(player);
        helper.setBlock(new BlockPos(14, 2, 14), Shop.COUNTER.get());
        VillagerEntityMCA seller = npc(helper, 13.5, 12.5, Shop.SELLER.get());
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(Shop.isSeller(seller) && seller.getOffers().size() >= 10, "sells " + seller.getOffers().size());
            helper.assertTrue(!Trips.ask(npc, player), "asks although they are there");
        });
        helper.runAfterDelay(61, () -> {
            // The room is smaller than the way they ask for: from outside.
            Vec3 far = helper.absoluteVec(new Vec3(2.5, 2, 2.5));
            npc.teleportTo(far.x, far.y + 24, far.z);
            npc.setNoGravity(true);
            player.teleportTo(far.x, far.y + 24, far.z);
            helper.assertTrue(Trips.ask(npc, player), "does not ask");
            // The shop of another test may be closer.
            npc.getPersistentData().getCompound("McaTogetherTrip").putLong("Shop", helper.absolutePos(new BlockPos(14, 2, 14)).asLong());
            helper.assertTrue(Trips.answer(player, true) == 1, "no answer");
            Vec3 near = helper.absoluteVec(new Vec3(12.5, 2, 9.5));
            npc.setNoGravity(false);
            npc.teleportTo(near.x, near.y, near.z);
            player.teleportTo(helper.getLevel(), near.x, near.y, near.z, 0, 0);
        });
        // The seller may have to walk back to the counter first.
        helper.runAfterDelay(110, () -> helper.succeedWhen(() -> {
            String wish = npc.getPersistentData().getString("McaTogetherWish");
            helper.assertTrue(!wish.isEmpty() && helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.AbstractVillager.class, npc.getBoundingBox().inflate(40), Shop::isSeller)
                    .stream().flatMap(each -> each.getOffers().stream()).anyMatch(offer -> OutfitItem.clothes(offer.getResult()).equals(wish)), "wishes for " + wish);
            helper.assertTrue(Outfits.likes(npc, wish), "does not like what they wished for");
            done(helper, player);
        }));
    }

    @GameTest(template = ARENA, batch = "remarks", timeoutTicks = 200)
    public static void noticesArmorAndEnemies(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        helper.assertTrue(Remarks.about(npc, player) == null, "nothing special: " + Remarks.about(npc, player));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        helper.assertTrue("hero".equals(Remarks.about(npc, player)), "armor: " + Remarks.about(npc, player));
        var piglin = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIGLIN, new BlockPos(9, 2, 9));
        helper.assertTrue("stranger".equals(Remarks.about(npc, player)), "strangers: " + Remarks.about(npc, player));
        var pillager = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PILLAGER, new BlockPos(9, 2, 6));
        helper.assertTrue("enemy".equals(Remarks.about(npc, player)), "enemies: " + Remarks.about(npc, player));
        piglin.discard();
        pillager.discard();
        done(helper, player);
    }

    @GameTest(template = ARENA, batch = "villages", timeoutTicks = 300)
    public static void shopsAreInTheVillages(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var pools = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.TEMPLATE_POOL);
        for (String style : new String[]{"plains", "desert", "savanna", "snowy", "taiga"}) {
            var pool = pools.get(new net.minecraft.resources.ResourceLocation("village/" + style + "/houses"));
            helper.assertTrue(pool != null && Shop.shops(pool) > 0, "no shop in " + style);
            helper.assertTrue(server.getStructureManager().get(McaTogether.id("cloth_shop_" + style)).isPresent(), "no building for " + style);
        }
        var level = helper.getLevel();
        var generator = level.getChunkSource().getGenerator();
        var structures = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        int all = 0;
        for (String style : new String[]{"plains", "desert", "savanna", "snowy", "taiga"}) {
            int found = 0;
            int pieces = 0;
            for (int i = 0; i < 10; i++) {
                var start = structures.get(new net.minecraft.resources.ResourceLocation("village_" + style)).generate(server.registryAccess(), generator, generator.getBiomeSource(),
                        level.getChunkSource().randomState(), server.getStructureManager(), 100 + i, new net.minecraft.world.level.ChunkPos(50 * i, 40), 0, level, biome -> true);
                pieces += start.getPieces().size();
                int here = (int) start.getPieces().stream().filter(piece -> piece.toString().contains("cloth_shop")).count();
                helper.assertTrue(here < 2, here + " shops in one village");
                found += here;
            }
            System.out.println("SHOPS " + style + " " + found + " in 10 villages with " + pieces + " pieces");
            all += found;
        }
        helper.assertTrue(all > 8, "only " + all + " shops in 50 villages");
        room(helper);
        var shop = server.getStructureManager().get(McaTogether.id("cloth_shop_plains")).orElseThrow();
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 3));
        shop.placeInWorld(helper.getLevel(), at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), helper.getLevel().random, 2);
        helper.runAfterDelay(150, () -> {
            var inside = new net.minecraft.world.phys.AABB(at).inflate(12);
            var sellers = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.AbstractVillager.class, inside, Shop::isSeller);
            helper.assertTrue(sellers.size() == 1 && sellers.get(0) instanceof VillagerEntityMCA, "sellers: " + sellers);
            helper.assertTrue(sellers.get(0).getOffers().size() >= 10, "sells " + sellers.get(0).getOffers().size());
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, inside).size() == 2, "no figures");
            helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, inside).forEach(net.minecraft.world.entity.Entity::discard);
            sellers.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    private static void bath(GameTestHelper helper, Act act) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        npc.getRelationships().marry(player);
        String clothes = npc.getClothes();
        helper.runAfterDelay(5, () -> {
            player.setOnGround(true);
            Scenes.ask(player, npc.getId(), act, 0);
            helper.assertTrue(Scenes.of(npc) == null, act + " without a bath");
            com.mcatogether.Bath.fill(helper.getLevel(), helper.absolutePos(new BlockPos(7, 2, 5)));
            Scenes.ask(player, npc.getId(), act, 0);
            helper.assertTrue(Scenes.of(npc) != null, act + " did not begin");
        });
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(Scenes.of(npc) != null, act + " broke off");
            for (var who : new net.minecraft.world.entity.LivingEntity[]{npc, player}) {
                helper.assertTrue(helper.getLevel().getBlockState(who.blockPosition()).getBlock() instanceof com.mcatogether.Bath, act + ": not in the bath: " + who);
            }
            helper.assertTrue(npc.getClothes().equals(clothes), "other clothes");
            player.setShiftKeyDown(true);
        });
        helper.runAfterDelay(206, () -> {
            helper.assertTrue(Scenes.of(npc) == null, act + " must end when the player sneaks");
            helper.assertTrue(!(helper.getLevel().getBlockState(npc.blockPosition()).getBlock() instanceof com.mcatogether.Bath), "stays in the bath");
            done(helper, player);
        });
    }

    @GameTest(template = ARENA, batch = "bath1", timeoutTicks = 300)
    public static void bathRelax(GameTestHelper helper) {
        bath(helper, Act.BATH_RELAX);
    }

    @GameTest(template = ARENA, batch = "bath1", timeoutTicks = 300)
    public static void bathShoulder(GameTestHelper helper) {
        bath(helper, Act.BATH_SHOULDER);
    }

    @GameTest(template = ARENA, batch = "bath1", timeoutTicks = 300)
    public static void bathHair(GameTestHelper helper) {
        bath(helper, Act.BATH_HAIR);
    }

    @GameTest(template = ARENA, batch = "bath1", timeoutTicks = 300)
    public static void bathSplash(GameTestHelper helper) {
        bath(helper, Act.BATH_SPLASH);
    }

    /** One item builds the whole tub, a click gets both in, and whichever part is broken, one item comes out. */
    @GameTest(template = ARENA, batch = "bath2", timeoutTicks = 300)
    public static void bathIsOneThing(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, 5.5, 5.5);
        VillagerEntityMCA npc = npc(helper, 5.5, 8.5, VillagerProfession.NONE);
        npc.getRelationships().marry(player);
        var level = helper.getLevel();
        BlockPos ground = helper.absolutePos(new BlockPos(7, 1, 5));
        for (int part = 0; part < 4; part++) {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.mcatogether.Bath.ITEM.get()));
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false);
            player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            java.util.Map<Integer, BlockPos> parts = new java.util.HashMap<>();
            BlockPos.betweenClosedStream(ground.offset(-2, 1, -2), ground.offset(2, 1, 2)).forEach(pos -> {
                var state = level.getBlockState(pos);
                if (state.getBlock() instanceof com.mcatogether.Bath) {
                    parts.put(state.getValue(com.mcatogether.Bath.PART), pos.immutable());
                }
            });
            helper.assertTrue(parts.size() == 4, "parts: " + parts);
            if (part == 0) {
                BlockPos pos = parts.get(2);
                level.getBlockState(pos).use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                helper.assertTrue(Scenes.of(player) != null, "a click does nothing");
                Scenes.stop(player);
            }
            level.destroyBlock(parts.get(part), true);
            for (BlockPos pos : parts.values()) {
                helper.assertTrue(level.getBlockState(pos).isAir(), "a piece stays: " + level.getBlockState(pos));
            }
            var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(ground).inflate(5),
                    item -> item.getItem().is(com.mcatogether.Bath.ITEM.get()));
            helper.assertTrue(items.size() == 1, "part " + part + " gives " + items.size() + " items");
            items.forEach(net.minecraft.world.entity.Entity::discard);
        }
        done(helper, player);
    }

    /** Every line that can be said in bed and in the bath exists in both languages. */
    @GameTest(template = ARENA)
    public static void linesInBedAndBath(GameTestHelper helper) throws java.io.IOException {
        for (String lang : new String[]{"en_us", "ru_ru"}) {
            try (var in = McaTogether.class.getResourceAsStream("/assets/mcatogether/lang/" + lang + ".json")) {
                var texts = net.minecraft.util.GsonHelper.parse(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                java.util.Map<String, Integer> all = new java.util.HashMap<>(java.util.Map.of("bed", 12, "bath", 12, "pillow", 12, "read", 8));
                for (Act act : Act.values()) {
                    if ((act.inBed() || act.bath()) && act.talks()) {
                        all.put("line." + act.id(), 4);
                    }
                }
                all.forEach((what, count) -> {
                    for (int i = 1; i <= count; i++) {
                        helper.assertTrue(texts.has("chat.mcatogether." + what + "." + i), lang + " lacks " + what + "." + i);
                    }
                });
            }
        }
        helper.succeed();
    }
}
