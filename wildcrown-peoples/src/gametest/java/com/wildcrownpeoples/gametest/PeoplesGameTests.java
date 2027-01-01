package com.wildcrownpeoples.gametest;

import com.mojang.authlib.GameProfile;
import com.wildcrownpeoples.GroupSpawner;
import com.wildcrownpeoples.People;
import com.wildcrownpeoples.Talk;
import com.wildcrownpeoples.WildcrownPeoples;
import com.wildcrownpeoples.city.CityPlan;
import com.wildcrownpeoples.entity.Member;
import com.wildcrownpeoples.quest.Quest;
import com.wildcrownpeoples.quest.Quests;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@GameTestHolder(WildcrownPeoples.ID)
@PrefixGameTestTemplate(false)
public final class PeoplesGameTests {
    private static final String ARENA = "arena";

    private PeoplesGameTests() {
    }

    private static void room(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 16, 8, 16)) {
            boolean edge = pos.getX() == 0 || pos.getX() == 16 || pos.getZ() == 0 || pos.getZ() == 16;
            helper.setBlock(pos, pos.getY() == 1 ? Blocks.DIRT : edge ? Blocks.STONE : Blocks.AIR);
        }
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-player"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(Vec3.atBottomCenterOf(at));
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, 0, 0);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        player.setHealth(400);
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        player.connection.disconnect(net.minecraft.network.chat.Component.literal("done"));
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static List<Member> group(GameTestHelper helper, People people) {
        // The real group maker; its members are then put into the arena.
        List<Member> members = GroupSpawner.group(helper.getLevel(), people, helper.absolutePos(new BlockPos(12, 2, 12)));
        for (Member member : members) {
            Vec3 spot = helper.absoluteVec(new Vec3(12.5 + members.indexOf(member) % 2, 2, 12.5));
            member.moveTo(spot.x, spot.y, spot.z);
        }
        return members;
    }

    @GameTest(template = ARENA, batch = "a1", timeoutTicks = 20)
    public static void groupsBelongToTheirLand(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var wanted : new Object[][]{{"desert", People.RAIDER}, {"badlands", People.RAIDER}, {"cherry_grove", People.SAMURAI}, {"plains", null}}) {
            var biome = biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME, new ResourceLocation((String) wanted[0])));
            helper.assertTrue(GroupSpawner.people(biome) == wanted[1], wanted[0] + " has " + GroupSpawner.people(biome));
        }
        helper.assertTrue(helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(WildcrownPeoples.id("tree_city")), "no tree city");
        helper.succeed();
    }

    @GameTest(template = ARENA, batch = "a2", timeoutTicks = 60)
    public static void groupHasOneLeaderAndANewOneAfterDeath(GameTestHelper helper) {
        room(helper);
        List<Member> members = group(helper, People.SAMURAI);
        helper.assertTrue(members.size() >= 4, "only " + members.size());
        helper.assertTrue(members.stream().filter(Member::isLeader).count() == 1, "leaders: " + members.stream().filter(Member::isLeader).count());
        members.stream().filter(Member::isLeader).findFirst().orElseThrow().kill();
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(members.stream().filter(member -> member.isAlive() && member.isLeader()).count() == 1, "no new leader");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, batch = "a3", timeoutTicks = 400)
    public static void leaderAsksAndPaymentGivesPeace(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, new BlockPos(3, 2, 3));
        player.getInventory().add(new ItemStack(Items.EMERALD, 64));
        List<Member> members = group(helper, People.RAIDER);
        Member leader = members.get(0);
        boolean[] paid = {false};
        int[] calm = {0};
        helper.onEachTick(() -> {
            if (!paid[0] && leader.toll().hasAsked()) {
                helper.assertTrue(leader.distanceTo(player) < 4, "asked from far away: " + leader.distanceTo(player));
                int price = leader.toll().price();
                Talk.answer(player, new Talk.Answer(leader.getId(), 0));
                helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 64 - price, "price " + price + ", left " + player.getInventory().countItem(Items.EMERALD));
                paid[0] = true;
            } else if (paid[0]) {
                helper.assertTrue(members.stream().allMatch(member -> member.hasPeaceWith(player) && member.getTarget() == null), "no peace");
                helper.assertTrue(!leader.toll().hasAsked(), "asked again");
                if (++calm[0] == 100) {
                    helper.assertTrue(player.getHealth() == 400, "hurt after paying");
                    done(helper, player);
                }
            }
        });
    }

    private static void refusal(GameTestHelper helper, People people, int answer, int emeralds) {
        room(helper);
        ServerPlayer player = player(helper, new BlockPos(3, 2, 3));
        player.getInventory().add(new ItemStack(Items.EMERALD, emeralds));
        List<Member> members = group(helper, people);
        boolean[] answered = {false};
        helper.onEachTick(() -> {
            if (!answered[0] && members.get(0).toll().hasAsked()) {
                helper.assertTrue(player.getHealth() == 400, "attacked before the answer");
                Talk.answer(player, new Talk.Answer(members.get(0).getId(), answer));
                answered[0] = true;
                helper.assertTrue(members.stream().allMatch(member -> member.getTarget() == player), "not everybody attacks");
            } else if (answered[0] && player.getHealth() < 400) {
                done(helper, player);
            }
        });
    }

    @GameTest(template = ARENA, batch = "a4", timeoutTicks = 500)
    public static void refusalMeansWar(GameTestHelper helper) {
        refusal(helper, People.SAMURAI, 1, 64);
    }

    @GameTest(template = ARENA, batch = "a5", timeoutTicks = 500)
    public static void payingWithoutEmeraldsMeansWar(GameTestHelper helper) {
        refusal(helper, People.RAIDER, 0, 1);
    }

    @GameTest(template = ARENA, batch = "a6", timeoutTicks = 300)
    public static void elvesArePeacefulUntilHit(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, new BlockPos(5, 2, 5));
        List<Member> members = group(helper, People.ELF);
        boolean[] hit = {false};
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(members.stream().allMatch(member -> member.getTarget() == null && !member.toll().hasAsked()), "elf not peaceful: " + members.stream().map(member -> member.getTarget() + " hurt by " + member.getLastHurtByMob()).toList());
            helper.assertTrue(player.getHealth() == 400, "hurt by elves");
            members.get(1).hurt(helper.getLevel().damageSources().playerAttack(player), 2);
            helper.assertTrue(members.stream().allMatch(member -> member.getTarget() == player), "elves do not help each other");
            hit[0] = true;
        });
        helper.onEachTick(() -> {
            if (hit[0] && player.getHealth() < 400) {
                done(helper, player);
            }
        });
    }

    @GameTest(template = ARENA, batch = "a7", timeoutTicks = 60)
    public static void plantingQuestFromAnElf(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, new BlockPos(5, 2, 5));
        Member elf = helper.spawn(WildcrownPeoples.TYPES.get(People.ELF).get(), new BlockPos(7, 2, 5));
        Quest offered = Quests.offer(player, elf);
        Talk.answer(player, new Talk.Answer(elf.getId(), 0));
        helper.assertTrue(Quests.current(player) == offered, "accepted " + Quests.current(player) + " instead of " + offered);
        Quests.give(player, Quest.PLANT_SAPLINGS);
        for (int i = 0; i < Quest.PLANT_SAPLINGS.count; i++) {
            BlockPos at = helper.absolutePos(new BlockPos(2 + i, 2, 10));
            var before = BlockSnapshot.create(helper.getLevel().dimension(), helper.getLevel(), at);
            helper.getLevel().setBlockAndUpdate(at, (i % 2 == 0 ? Blocks.OAK_SAPLING : Blocks.STONE).defaultBlockState());
            net.minecraftforge.event.ForgeEventFactory.onBlockPlace(player, before, Direction.UP);
        }
        helper.assertTrue(Quests.done(player, Quest.PLANT_SAPLINGS) == Quest.PLANT_SAPLINGS.count / 2, "counted " + Quests.done(player, Quest.PLANT_SAPLINGS));
        done(helper, player);
    }

    @GameTest(template = ARENA, batch = "a8", timeoutTicks = 60)
    public static void bringingQuestTakesThingsAndRewards(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, new BlockPos(5, 2, 5));
        Member elf = helper.spawn(WildcrownPeoples.TYPES.get(People.ELF).get(), new BlockPos(7, 2, 5));
        Quests.give(player, Quest.BRING_FLOWERS);
        player.getInventory().add(new ItemStack(Items.POPPY, 7));
        player.getInventory().add(new ItemStack(Items.DANDELION, 8));
        helper.assertTrue(Quests.done(player, Quest.BRING_FLOWERS) == 12, "found " + Quests.done(player, Quest.BRING_FLOWERS));
        Talk.answer(player, new Talk.Answer(elf.getId(), 0));
        helper.assertTrue(Quests.current(player) == null, "quest still open");
        helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == Quest.BRING_FLOWERS.emeralds, "no emeralds");
        helper.assertTrue(player.getInventory().countItem(Items.POPPY) + player.getInventory().countItem(Items.DANDELION) == 3, "wrong number taken");
        done(helper, player);
    }

    @GameTest(template = ARENA, batch = "a9", timeoutTicks = 20)
    public static void memberIsKeptInTheSave(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(5, 2, 5));
        Member member = helper.spawn(WildcrownPeoples.TYPES.get(People.RAIDER).get(), new BlockPos(7, 2, 5));
        member.makeLeader();
        member.makePeace(player, 1000);
        CompoundTag tag = new CompoundTag();
        member.addAdditionalSaveData(tag);
        Member copy = WildcrownPeoples.TYPES.get(People.RAIDER).get().create(helper.getLevel());
        copy.readAdditionalSaveData(tag);
        helper.assertTrue(copy.isLeader() && copy.group().equals(member.group()) && copy.hasPeaceWith(player) && copy.look() == 0, "something lost");
        done(helper, player);
    }

    // The tree city: everybody can walk from the ground to every elf.

    private static double floor(CityPlan city, BlockPos at, int ground) {
        BlockState state = city.blocks.get(at.asLong());
        if (state == null) {
            return at.getY() < ground && !city.blocks.containsKey(at.asLong()) ? 1 : 0;
        }
        if (state.getBlock() instanceof SlabBlock) {
            return state.getValue(SlabBlock.TYPE) == SlabType.BOTTOM ? 0.5 : 1;
        }
        return state.getBlock() instanceof FenceBlock ? 1.5 : state.is(Blocks.LANTERN) || state.is(Blocks.CHAIN) ? 1.4 : 1;
    }

    /** Height at which one can stand in this column near this height, or NaN. */
    private static double stand(CityPlan city, int x, int z, double from, int ground) {
        for (int y = (int) Math.floor(from + 0.6); y >= from - 3; y--) {
            BlockPos at = new BlockPos(x, y - 1, z);
            for (int up = 1; up >= 0; up--) {
                double top = floor(city, at.above(up), ground);
                double feet = y - 1 + up + top;
                if (top > 0 && top <= 1 && feet <= from + 0.6 && feet >= from - 3) {
                    boolean free = true;
                    for (int block = (int) Math.floor(feet + 0.01); block < feet + 1.8; block++) {
                        BlockPos body = new BlockPos(x, block, z);
                        double solid = floor(city, body, ground);
                        if (solid > 0 && block + solid > feet + 0.01) {
                            BlockState state = city.blocks.get(body.asLong());
                            double bottom = state != null && state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.TOP ? 0.5 : 0;
                            free &= block + bottom >= feet + 1.8;
                        }
                    }
                    if (free) {
                        return feet;
                    }
                }
            }
        }
        return Double.NaN;
    }

    @GameTest(template = ARENA, batch = "b1", timeoutTicks = 400)
    public static void everyElfCanBeReachedOnFoot(GameTestHelper helper) {
        for (long seed = -60; seed < 60; seed++) {
            for (int[] grounds : new int[][]{seed % 2 == 0 ? new int[]{70, 70, 70, 70, 70, 70} : new int[]{70, 64, 76, 82, 68, 71}}) {
                CityPlan city = new CityPlan(seed * 7919, grounds);
                int ground = grounds[0];
                record Spot(int x, int z, double y) {
                }
                Set<Spot> seen = new HashSet<>();
                ArrayDeque<Spot> open = new ArrayDeque<>();
                // Between two of the outer trees.
                BlockPos between = CityPlan.foot(seed * 7919, 1).offset(CityPlan.foot(seed * 7919, 2));
                open.add(new Spot(between.getX() * 2 / 5, between.getZ() * 2 / 5, ground));
                while (!open.isEmpty()) {
                    Spot spot = open.poll();
                    for (Direction way : Direction.Plane.HORIZONTAL) {
                        int x = spot.x + way.getStepX();
                        int z = spot.z + way.getStepZ();
                        double y = Math.abs(x) > 50 || Math.abs(z) > 50 ? Double.NaN : stand(city, x, z, spot.y, ground);
                        if (!Double.isNaN(y) && seen.add(new Spot(x, z, y))) {
                            open.add(new Spot(x, z, y));
                        }
                    }
                }
                for (BlockPos elf : city.elves) {
                    if (seen.stream().noneMatch(spot -> spot.x == elf.getX() && spot.z == elf.getZ() && Math.abs(spot.y - elf.getY()) < 0.6)) {
                        for (int up = -1; up < 3; up++) {
                            StringBuilder map = new StringBuilder("\nMAP " + (elf.getY() + up));
                            for (int z = elf.getZ() - 12; z <= elf.getZ() + 12; z++) {
                                map.append("\nMAP ");
                                for (int x = elf.getX() - 14; x <= elf.getX() + 14; x++) {
                                    BlockState state = city.blocks.get(BlockPos.asLong(x, elf.getY() + up, z));
                                    int there = x;
                                    int here = z;
                                    map.append(x == elf.getX() && z == elf.getZ() ? 'E' : state != null ? net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().charAt(0)
                                            : seen.stream().anyMatch(spot -> spot.x == there && spot.z == here && Math.abs(spot.y - elf.getY()) < 0.6) ? '.' : ' ');
                                }
                            }
                            System.out.println(map);
                        }
                    }
                    helper.assertTrue(seen.stream().anyMatch(spot -> spot.x == elf.getX() && spot.z == elf.getZ() && Math.abs(spot.y - elf.getY()) < 0.6),
                            "seed " + seed * 7919 + ": elf at " + elf.toShortString() + " cannot be reached; highest place "
                                    + seen.stream().mapToDouble(Spot::y).max().orElse(-1) + ", deck " + CityPlan.deck(grounds));
                }
                for (long at : city.blocks.keySet()) {
                    helper.assertTrue(Math.abs(BlockPos.getX(at)) <= CityPlan.REACH && Math.abs(BlockPos.getZ(at)) <= CityPlan.REACH,
                            "block outside: " + BlockPos.of(at).toShortString());
                }
            }
        }
        helper.succeed();
    }
}
